-- =============================================================================
-- Migración V5: Módulo de Autenticación Compartida (Web + Móvil Flutter)
-- y ampliación de longitudes de nombres mexicanos (2 a 70 caracteres)
-- Propietario: Gerardo Manzano
-- =============================================================================

-- Ampliar columnas de nombre y apellidos en clientes a 70 caracteres
ALTER TABLE clientes
    ALTER COLUMN nombre TYPE VARCHAR(70),
    ALTER COLUMN segundo_nombre TYPE VARCHAR(70),
    ALTER COLUMN apellido_paterno TYPE VARCHAR(70),
    ALTER COLUMN apellido_materno TYPE VARCHAR(70);

-- Tabla de Usuarios para autenticación compartida Web y Móvil
CREATE TABLE IF NOT EXISTS usuarios (
    id                  BIGSERIAL PRIMARY KEY,
    cliente_id          BIGINT          NOT NULL,
    username            VARCHAR(50)     NOT NULL,
    correo_electronico  VARCHAR(100)    NOT NULL,
    password_hash       VARCHAR(100)    NOT NULL,
    activo              BOOLEAN         NOT NULL DEFAULT TRUE,
    fecha_creacion      TIMESTAMP       NOT NULL DEFAULT CURRENT_TIMESTAMP,
    fecha_actualizacion TIMESTAMP       NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uq_usuarios_cliente UNIQUE (cliente_id),
    CONSTRAINT uq_usuarios_username UNIQUE (username),
    CONSTRAINT uq_usuarios_correo UNIQUE (correo_electronico),
    CONSTRAINT fk_usuarios_cliente FOREIGN KEY (cliente_id) REFERENCES clientes(id) ON DELETE CASCADE
);

CREATE INDEX IF NOT EXISTS idx_usuarios_username ON usuarios(username);
CREATE INDEX IF NOT EXISTS idx_usuarios_correo ON usuarios(correo_electronico);

-- Tabla de Tokens Revocados para cierre de sesión seguro (logout real)
CREATE TABLE IF NOT EXISTS revoked_tokens (
    id               BIGSERIAL PRIMARY KEY,
    token_hash       VARCHAR(64)     NOT NULL,
    fecha_revocacion TIMESTAMP       NOT NULL DEFAULT CURRENT_TIMESTAMP,
    fecha_expiracion TIMESTAMP       NOT NULL,
    CONSTRAINT uq_revoked_tokens_hash UNIQUE (token_hash)
);

CREATE INDEX IF NOT EXISTS idx_revoked_tokens_hash ON revoked_tokens(token_hash);

-- Columna de logotipo del proveedor en historial de transacciones
ALTER TABLE transacciones
    ADD COLUMN IF NOT EXISTS logo_proveedor VARCHAR(500);
