-- =============================================================================
-- Migración: 20260822_04_drop_estudiante_carrera_texto
-- Objetivo:  Retirar la columna de texto libre `estudiante.carrera`, ya
--            sustituida por la referencia `estudiante.carrera_id` al catálogo
--            `carrera` (migración 20260822_03_catalogo_carrera.sql).
--
-- Propiedades:
--   IDEMPOTENTE   — DROP COLUMN IF EXISTS; una segunda ejecución no altera nada.
--   TRANSACCIONAL — BEGIN ... COMMIT; la verificación previa aborta con ROLLBACK
--                   si el catálogo no está completamente poblado.
--
-- Precondiciones verificadas antes de ejecutar (Fases 4-6):
--   · Ningún punto del código referencia la columna de texto. El único uso
--     previo era Estudiante.getCarrera(), que ahora es una propiedad derivada
--     (@Transient) que lee el nombre desde el catálogo, por lo que los
--     consumidores (ActaServiceImpl, la API REST y el frontend) no cambian.
--     Comprobado con búsqueda sobre src/ del backend y del frontend.
--   · Suite completa en verde: 117 pruebas, 0 fallos (110 preexistentes + 7
--     nuevas de la normalización).
--   · La aplicación arranca con spring.jpa.hibernate.ddl-auto=validate sin
--     errores de validación de esquema.
--
-- Filas afectadas esperadas: 0 filas de datos; 1 columna eliminada. El dato de
--   la carrera no se pierde: vive en `carrera.nombre` y se alcanza por la FK.
--
-- Reversión:   Respaldo previo en docs/respaldos/ (pg_dump completo).
--              Reversión manual:
--                ALTER TABLE estudiante ADD COLUMN carrera VARCHAR(180);
--                UPDATE estudiante e SET carrera = c.nombre
--                  FROM carrera c WHERE c.id = e.carrera_id;
--                ALTER TABLE estudiante ALTER COLUMN carrera SET NOT NULL;
--
-- Nivel de control (Protocolo Pressman, Tabla 2): Nivel 3 — altera el modelo de
--              datos. Ejecutada con análisis de impacto y plan de reversión.
-- =============================================================================

\echo '=== ESTADO ANTES ==='

SELECT column_name, data_type, is_nullable
FROM information_schema.columns
WHERE table_name = 'estudiante'
ORDER BY ordinal_position;

BEGIN;

-- ── Verificación previa: el catálogo cubre a todos los estudiantes ───────────
DO $$
DECLARE
    sin_asignar bigint;
    discrepantes bigint;
BEGIN
    SELECT count(*) INTO sin_asignar FROM estudiante WHERE carrera_id IS NULL;
    IF sin_asignar > 0 THEN
        RAISE EXCEPTION 'ABORTADO: % fila(s) sin carrera_id; la columna de texto no puede eliminarse', sin_asignar;
    END IF;

    -- Si la columna de texto aún existe, el nombre del catálogo debe coincidir
    -- con ella en todas las filas antes de descartarla.
    IF EXISTS (
        SELECT 1 FROM information_schema.columns
        WHERE table_name = 'estudiante' AND column_name = 'carrera'
    ) THEN
        EXECUTE '
            SELECT count(*)
            FROM estudiante e
            JOIN carrera c ON c.id = e.carrera_id
            WHERE btrim(e.carrera) IS DISTINCT FROM c.nombre'
        INTO discrepantes;

        IF discrepantes > 0 THEN
            RAISE EXCEPTION 'ABORTADO: % fila(s) donde el texto y el catalogo no coinciden', discrepantes;
        END IF;

        RAISE NOTICE 'VERIFICACION OK: texto y catalogo coinciden en todas las filas';
    ELSE
        RAISE NOTICE 'La columna de texto ya no existe; nada que eliminar';
    END IF;
END $$;

-- ── Eliminación de la columna de texto ───────────────────────────────────────
ALTER TABLE estudiante DROP COLUMN IF EXISTS carrera;

COMMIT;

\echo '=== ESTADO DESPUES ==='

SELECT column_name, data_type, is_nullable
FROM information_schema.columns
WHERE table_name = 'estudiante'
ORDER BY ordinal_position;

SELECT e.id AS estudiante_id, c.nombre AS carrera
FROM estudiante e
JOIN carrera c ON c.id = e.carrera_id
ORDER BY e.id;
