-- =============================================================================
-- Migración V6: Google Authenticator 2FA (TOTP), Bloqueo por fallos (423),
-- Refresh Tokens rotatorios, Confirmation Tokens (120s) y Catálogos Onboarding
-- Propietario: Gerardo Manzano
-- =============================================================================

-- 1. Ampliar usuarios para Google Authenticator TOTP y control de intentos fallidos
ALTER TABLE usuarios
    ADD COLUMN IF NOT EXISTS totp_secret VARCHAR(64),
    ADD COLUMN IF NOT EXISTS totp_enabled BOOLEAN NOT NULL DEFAULT FALSE,
    ADD COLUMN IF NOT EXISTS failed_attempts INTEGER NOT NULL DEFAULT 0,
    ADD COLUMN IF NOT EXISTS locked_until TIMESTAMP;

-- 2. Ajustes en clientes para reglas de onboarding (apellido materno opcional, catálogos, límite de operación, teléfono único)
ALTER TABLE clientes
    ALTER COLUMN apellido_materno DROP NOT NULL;

ALTER TABLE clientes
    ADD COLUMN IF NOT EXISTS entidad_nacimiento VARCHAR(4),
    ADD COLUMN IF NOT EXISTS clave_entidad VARCHAR(2),
    ADD COLUMN IF NOT EXISTS id_genero INTEGER,
    ADD COLUMN IF NOT EXISTS id_nacionalidad INTEGER,
    ADD COLUMN IF NOT EXISTS id_estado_civil INTEGER,
    ADD COLUMN IF NOT EXISTS id_profesion INTEGER,
    ADD COLUMN IF NOT EXISTS id_monto_operacion INTEGER,
    ADD COLUMN IF NOT EXISTS monto_operacion_max NUMERIC(15, 2);

DO $$
BEGIN
    IF NOT EXISTS (
        SELECT 1 FROM pg_constraint WHERE conname = 'uq_clientes_telefono_movil'
    ) THEN
        ALTER TABLE clientes ADD CONSTRAINT uq_clientes_telefono_movil UNIQUE (telefono_movil);
    END IF;
END $$;

-- 3. Tabla de Refresh Tokens rotatorios
CREATE TABLE IF NOT EXISTS refresh_tokens (
    id                  BIGSERIAL PRIMARY KEY,
    usuario_id          BIGINT          NOT NULL,
    token_hash          VARCHAR(64)     NOT NULL,
    revoked             BOOLEAN         NOT NULL DEFAULT FALSE,
    fecha_creacion      TIMESTAMP       NOT NULL DEFAULT CURRENT_TIMESTAMP,
    fecha_expiracion    TIMESTAMP       NOT NULL,
    CONSTRAINT uq_refresh_tokens_hash UNIQUE (token_hash),
    CONSTRAINT fk_refresh_tokens_usuario FOREIGN KEY (usuario_id) REFERENCES usuarios(id) ON DELETE CASCADE
);

CREATE INDEX IF NOT EXISTS idx_refresh_tokens_hash ON refresh_tokens(token_hash);

-- 4. Tabla de Retos 2FA de Login (TTL 5 min, máx 5 intentos)
CREATE TABLE IF NOT EXISTS auth_challenges (
    id                  BIGSERIAL PRIMARY KEY,
    usuario_id          BIGINT          NOT NULL,
    challenge_hash      VARCHAR(64)     NOT NULL,
    intentos            INTEGER         NOT NULL DEFAULT 0,
    usado               BOOLEAN         NOT NULL DEFAULT FALSE,
    fecha_creacion      TIMESTAMP       NOT NULL DEFAULT CURRENT_TIMESTAMP,
    fecha_expiracion    TIMESTAMP       NOT NULL,
    CONSTRAINT uq_auth_challenges_hash UNIQUE (challenge_hash),
    CONSTRAINT fk_auth_challenges_usuario FOREIGN KEY (usuario_id) REFERENCES usuarios(id) ON DELETE CASCADE
);

-- 5. Tabla de Tokens de Confirmación de Pago (X-Confirmation-Token, TTL 120 s, un solo uso)
CREATE TABLE IF NOT EXISTS confirmation_tokens (
    id                  BIGSERIAL PRIMARY KEY,
    usuario_id          BIGINT          NOT NULL,
    token_hash          VARCHAR(64)     NOT NULL,
    usado               BOOLEAN         NOT NULL DEFAULT FALSE,
    fecha_creacion      TIMESTAMP       NOT NULL DEFAULT CURRENT_TIMESTAMP,
    fecha_expiracion    TIMESTAMP       NOT NULL,
    CONSTRAINT uq_confirmation_tokens_hash UNIQUE (token_hash),
    CONSTRAINT fk_confirmation_tokens_usuario FOREIGN KEY (usuario_id) REFERENCES usuarios(id) ON DELETE CASCADE
);
