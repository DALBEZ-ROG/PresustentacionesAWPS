-- =============================================================================
-- Migración: 20260822_02_solicitud_periodo_academico
-- Discrepancia: D4 — El artefacto declara "una única solicitud por estudiante y
--               período académico"; la tabla `solicitud` no tenía vínculo alguno
--               con `periodo_academico` y la unicidad se aplicaba globalmente.
-- Objetivo:     Añadir `periodo_academico_id`, su clave foránea y un índice único
--               parcial que haga cumplir la regla declarada.
--
-- Propiedades:
--   IDEMPOTENTE   — todas las sentencias usan IF NOT EXISTS o un guard equivalente;
--                   una segunda ejecución no altera nada.
--   TRANSACCIONAL — BEGIN ... COMMIT; ante cualquier error, ROLLBACK completo.
--
-- Análisis previo (ejecutado antes de esta migración):
--   · solicitud: 2 filas; 1 en estado activo (no SUSPENDIDA/RECHAZADA).
--   · periodo_academico: 1 período, activo.
--   · Conflictos de unicidad proyectados sobre (estudiante_id, periodo_academico_id)
--     para filas activas: 0 (consulta de duplicados devolvió conjunto vacío).
--
-- Alcance del índice: PARCIAL. Solo restringe las solicitudes en curso; un
--   estudiante cuya solicitud fue SUSPENDIDA o RECHAZADA puede volver a
--   presentar otra en el mismo período, que es la regla de negocio vigente
--   implementada en SolicitudServiceImpl.crearSolicitud.
--
-- Reversión:   Respaldo previo en docs/respaldos/ (pg_dump completo).
--              Reversión manual:
--                DROP INDEX IF EXISTS ux_solicitud_estudiante_periodo_activa;
--                ALTER TABLE solicitud DROP CONSTRAINT IF EXISTS fk_solicitud_periodo;
--                ALTER TABLE solicitud DROP COLUMN IF EXISTS periodo_academico_id;
--
-- Nivel de control (Protocolo Pressman, Tabla 2): Nivel 3 — altera el modelo de
--              datos. Ejecutada con análisis de impacto y plan de reversión.
-- =============================================================================

\echo '=== ESTADO ANTES ==='
SELECT column_name, data_type, is_nullable
FROM information_schema.columns
WHERE table_name = 'solicitud' AND column_name = 'periodo_academico_id';

SELECT count(*) AS solicitudes_total,
       count(*) FILTER (WHERE estado NOT IN ('SUSPENDIDA','RECHAZADA')) AS activas
FROM solicitud;

BEGIN;

-- 1) Columna de vínculo al período académico
ALTER TABLE solicitud
    ADD COLUMN IF NOT EXISTS periodo_academico_id BIGINT;

-- 2) Clave foránea hacia periodo_academico (guard: solo si aún no existe)
DO $$
BEGIN
    IF NOT EXISTS (
        SELECT 1 FROM information_schema.table_constraints
        WHERE constraint_name = 'fk_solicitud_periodo'
          AND table_name = 'solicitud'
    ) THEN
        ALTER TABLE solicitud
            ADD CONSTRAINT fk_solicitud_periodo
            FOREIGN KEY (periodo_academico_id)
            REFERENCES periodo_academico (id);
    END IF;
END
$$;

-- 3) Relleno de las filas existentes: se asigna el período cuyo rango de fechas
--    contiene la fecha de registro de la solicitud. Idempotente: solo toca las
--    filas que aún no tienen período asignado.
UPDATE solicitud s
SET periodo_academico_id = (
        SELECT p.id FROM periodo_academico p
        WHERE s.fecha_registro::date BETWEEN p.fecha_inicio AND p.fecha_fin
        ORDER BY p.id LIMIT 1
    )
WHERE s.periodo_academico_id IS NULL;

-- 4) Índice único PARCIAL: una sola solicitud en curso por estudiante y período.
--    Excluye SUSPENDIDA y RECHAZADA, que sí permiten volver a presentar.
CREATE UNIQUE INDEX IF NOT EXISTS ux_solicitud_estudiante_periodo_activa
    ON solicitud (estudiante_id, periodo_academico_id)
    WHERE estado NOT IN ('SUSPENDIDA', 'RECHAZADA');

COMMIT;

\echo '=== ESTADO DESPUES ==='
SELECT column_name, data_type, is_nullable
FROM information_schema.columns
WHERE table_name = 'solicitud' AND column_name = 'periodo_academico_id';

\echo '--- clave foranea ---'
SELECT constraint_name FROM information_schema.table_constraints
WHERE table_name = 'solicitud' AND constraint_name = 'fk_solicitud_periodo';

\echo '--- indice unico parcial ---'
SELECT indexname, indexdef FROM pg_indexes
WHERE tablename = 'solicitud' AND indexname = 'ux_solicitud_estudiante_periodo_activa';

\echo '--- relleno aplicado ---'
SELECT id, estudiante_id, estado, periodo_academico_id FROM solicitud ORDER BY id;
