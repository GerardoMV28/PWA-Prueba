-- =============================================================================
-- Migración V4: Tabla de Personas (Módulo Base SF)
-- Propietario: Gerardo Manzano
-- =============================================================================

CREATE TABLE IF NOT EXISTS personas (
    id               SERIAL PRIMARY KEY,
    nombre           VARCHAR(100) NOT NULL,
    apellido_paterno VARCHAR(100),
    apellido_materno VARCHAR(100)
);

CREATE INDEX IF NOT EXISTS idx_personas_nombre ON personas(nombre);
