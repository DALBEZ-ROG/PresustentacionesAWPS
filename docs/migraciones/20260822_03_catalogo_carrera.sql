-- =============================================================================
-- Migración: 20260822_03_catalogo_carrera
-- Discrepancia: El modelo entidad-relación del proyecto declara un catálogo de
--               carreras, pero la implementación guardaba la carrera del
--               estudiante como texto libre en `estudiante.carrera VARCHAR(180)`,
--               sin clave foránea hacia catálogo alguno. El dato estaba
--               desnormalizado respecto del diseño.
-- Objetivo:     Crear la tabla catálogo `carrera`, poblarla con los valores
--               realmente presentes, añadir `estudiante.carrera_id` con su clave
--               foránea explícita y rellenarla en todas las filas existentes.
--
-- Propiedades:
--   IDEMPOTENTE   — todas las sentencias usan IF NOT EXISTS, ON CONFLICT o un
--                   guard equivalente; una segunda ejecución no altera nada.
--   TRANSACCIONAL — BEGIN ... COMMIT; la verificación final aborta con ROLLBACK
--                   si queda alguna fila sin asignar o alguna referencia huérfana.
--
-- Análisis previo (Fase 1, ejecutado antes de esta migración):
--   · No existe tabla `carrera` ni `carreras` en el esquema public.
--   · estudiante: 3 filas. Única FK previa: usuario_id -> usuarios(id).
--   · Valores distintos de estudiante.carrera:
--       'Ingeniería en Software' (largo 22) ....... 3 filas
--     Nulos: 0.  Cadenas vacías: 0.  Distintos: 1.  Distintos normalizados
--     (upper+btrim): 1  =>  el mapeo es unívoco, sin variantes de escritura.
--
-- Mapeo aplicado:
--   'Ingeniería en Software'  ->  carrera.nombre = 'Ingeniería en Software'
--
-- Filas afectadas esperadas:
--   · INSERT INTO carrera ............ 1 fila
--   · UPDATE estudiante.carrera_id ... 3 filas
--
-- Alcance: esta migración NO elimina la columna de texto `estudiante.carrera`.
--   La convivencia de ambas columnas es deliberada: permite adaptar el código y
--   ejecutar la suite completa antes de retirar la columna vieja. La eliminación
--   es objeto de la migración 20260822_04_drop_estudiante_carrera_texto.sql.
--
-- Reversión:   Respaldo previo en docs/respaldos/ (pg_dump completo).
--              Reversión manual:
--                ALTER TABLE estudiante DROP CONSTRAINT IF EXISTS fk_estudiante_carrera;
--                ALTER TABLE estudiante DROP COLUMN IF EXISTS carrera_id;
--                DROP TABLE IF EXISTS carrera;
--
-- Nivel de control (Protocolo Pressman, Tabla 2): Nivel 3 — altera el modelo de
--              datos. Ejecutada con análisis de impacto y plan de reversión.
-- =============================================================================

\echo '=== ESTADO ANTES ==='

SELECT to_regclass('public.carrera') AS tabla_carrera_existe;

SELECT column_name, data_type, character_maximum_length, is_nullable
FROM information_schema.columns
WHERE table_name = 'estudiante'
ORDER BY ordinal_position;

SELECT carrera, count(*) AS filas
FROM estudiante
GROUP BY carrera
ORDER BY filas DESC, carrera;

SELECT count(*) AS estudiantes_total,
       count(*) FILTER (WHERE carrera IS NULL)        AS carrera_nula,
       count(*) FILTER (WHERE btrim(carrera) = '')    AS carrera_vacia,
       count(DISTINCT btrim(carrera))                 AS valores_distintos
FROM estudiante;

BEGIN;

-- ── 1. Tabla catálogo ────────────────────────────────────────────────────────
-- Se crea solo si no existe; si ya existiera se reutiliza tal cual.
CREATE TABLE IF NOT EXISTS carrera (
    id     BIGSERIAL     NOT NULL,
    nombre VARCHAR(180)  NOT NULL,
    CONSTRAINT pk_carrera PRIMARY KEY (id)
);

-- Unicidad sobre el nombre. Se añade fuera del CREATE TABLE para que una
-- ejecución sobre una tabla `carrera` preexistente también quede restringida.
DO $$
BEGIN
    IF NOT EXISTS (
        SELECT 1 FROM pg_constraint WHERE conname = 'uk_carrera_nombre'
    ) THEN
        ALTER TABLE carrera ADD CONSTRAINT uk_carrera_nombre UNIQUE (nombre);
    END IF;
END $$;

-- ── 2. Carga del catálogo desde los valores realmente presentes ──────────────
INSERT INTO carrera (nombre)
SELECT DISTINCT btrim(e.carrera)
FROM estudiante e
WHERE e.carrera IS NOT NULL
  AND btrim(e.carrera) <> ''
ON CONFLICT (nombre) DO NOTHING;

-- ── 3. Columna de referencia y clave foránea con nombre explícito ────────────
ALTER TABLE estudiante ADD COLUMN IF NOT EXISTS carrera_id BIGINT;

DO $$
BEGIN
    IF NOT EXISTS (
        SELECT 1 FROM pg_constraint WHERE conname = 'fk_estudiante_carrera'
    ) THEN
        ALTER TABLE estudiante
            ADD CONSTRAINT fk_estudiante_carrera
            FOREIGN KEY (carrera_id) REFERENCES carrera (id);
    END IF;
END $$;

-- ── 4. Relleno de carrera_id según el mapeo ──────────────────────────────────
UPDATE estudiante e
SET    carrera_id = c.id
FROM   carrera c
WHERE  c.nombre = btrim(e.carrera)
  AND  e.carrera_id IS DISTINCT FROM c.id;

-- ── 5. La referencia pasa a ser obligatoria ──────────────────────────────────
-- Solo se aplica si ya no queda ninguna fila sin asignar; en caso contrario la
-- verificación del paso 6 aborta la transacción.
DO $$
BEGIN
    IF NOT EXISTS (SELECT 1 FROM estudiante WHERE carrera_id IS NULL) THEN
        ALTER TABLE estudiante ALTER COLUMN carrera_id SET NOT NULL;
    END IF;
END $$;

-- ── 6. Verificación dentro de la misma transacción ───────────────────────────
DO $$
DECLARE
    sin_asignar bigint;
    huerfanas   bigint;
    en_catalogo bigint;
BEGIN
    SELECT count(*) INTO sin_asignar FROM estudiante WHERE carrera_id IS NULL;

    SELECT count(*) INTO huerfanas
    FROM estudiante e
    LEFT JOIN carrera c ON c.id = e.carrera_id
    WHERE e.carrera_id IS NOT NULL AND c.id IS NULL;

    SELECT count(*) INTO en_catalogo FROM carrera;

    IF sin_asignar > 0 THEN
        RAISE EXCEPTION 'VERIFICACION FALLIDA: % fila(s) de estudiante con carrera_id NULL', sin_asignar;
    END IF;

    IF huerfanas > 0 THEN
        RAISE EXCEPTION 'VERIFICACION FALLIDA: % referencia(s) huerfana(s) en estudiante.carrera_id', huerfanas;
    END IF;

    IF en_catalogo = 0 THEN
        RAISE EXCEPTION 'VERIFICACION FALLIDA: el catalogo carrera quedo vacio';
    END IF;

    RAISE NOTICE 'VERIFICACION OK: % carrera(s) en catalogo, 0 filas sin asignar, 0 huerfanas', en_catalogo;
END $$;

COMMIT;

\echo '=== ESTADO DESPUES ==='

SELECT column_name, data_type, is_nullable
FROM information_schema.columns
WHERE table_name = 'estudiante' AND column_name IN ('carrera', 'carrera_id')
ORDER BY column_name;

SELECT con.conname, pg_get_constraintdef(con.oid) AS definicion
FROM pg_constraint con
JOIN pg_class rel ON rel.oid = con.conrelid
WHERE rel.relname = 'estudiante' AND con.contype = 'f'
ORDER BY con.conname;

SELECT id, nombre FROM carrera ORDER BY id;

SELECT c.nombre AS carrera_catalogo, count(e.id) AS estudiantes
FROM carrera c
LEFT JOIN estudiante e ON e.carrera_id = c.id
GROUP BY c.nombre
ORDER BY c.nombre;
