-- The legacy users table was removed by migration 003.
-- Rename the local-auth tables in place, preserving their data and relationships.
ALTER TABLE app_users RENAME TO users;
ALTER TABLE app_user_credentials RENAME TO user_credentials;
ALTER TABLE app_user_roles RENAME TO user_roles;

ALTER TABLE users RENAME CONSTRAINT app_users_pkey TO users_pkey;
ALTER INDEX app_users_normalized_email_uq RENAME TO users_normalized_email_uq;

ALTER TABLE user_credentials RENAME CONSTRAINT app_user_credentials_pkey TO user_credentials_pkey;
ALTER TABLE user_credentials RENAME CONSTRAINT app_user_credentials_user_id_fkey TO user_credentials_user_id_fkey;

ALTER TABLE user_roles RENAME CONSTRAINT app_user_roles_pkey TO user_roles_pkey;
ALTER TABLE user_roles RENAME CONSTRAINT app_user_roles_user_id_fkey TO user_roles_user_id_fkey;
ALTER TABLE user_roles RENAME CONSTRAINT app_user_roles_role_name_check TO user_roles_role_name_check;
ALTER TABLE user_roles RENAME CONSTRAINT app_user_roles_user_role_uq TO user_roles_user_role_uq;
