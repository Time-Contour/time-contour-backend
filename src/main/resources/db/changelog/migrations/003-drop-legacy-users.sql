-- Local authentication uses app_users. Legacy Keycloak users are no longer needed.
-- RESTRICT prevents removal if an unexpected database object still depends on this table.
DROP TABLE IF EXISTS users RESTRICT;
