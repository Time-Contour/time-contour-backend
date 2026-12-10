-- New local-auth tables start empty. Legacy users are neither copied nor changed.
CREATE TABLE app_users (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    email VARCHAR(255) NOT NULL,
    first_name VARCHAR(100),
    last_name VARCHAR(100),
    version BIGINT NOT NULL DEFAULT 0,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE UNIQUE INDEX app_users_normalized_email_uq ON app_users (lower(btrim(email)));

CREATE TABLE app_user_credentials (
    user_id UUID PRIMARY KEY REFERENCES app_users(id) ON DELETE CASCADE,
    password_hash VARCHAR(255) NOT NULL,
    version BIGINT NOT NULL DEFAULT 0
);

CREATE TABLE app_user_roles (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id UUID NOT NULL REFERENCES app_users(id) ON DELETE CASCADE,
    role_name VARCHAR(32) NOT NULL CHECK (role_name IN ('USER', 'ADMIN')),
    CONSTRAINT app_user_roles_user_role_uq UNIQUE (user_id, role_name)
);
