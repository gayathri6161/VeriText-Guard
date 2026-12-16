-- ==============================================================================
-- VeriText Guard - Fresh PostgreSQL Development Database Setup (Step 5)
-- ==============================================================================
-- Creates a dedicated, empty database (veritext_guard_dev) for VeriText Guard.
-- Do NOT create application tables or migrations in Step 5.
--
-- Usage (run as a PostgreSQL superuser, e.g. postgres):
--   1. Replace 'CHANGE_ME_LOCAL_DB_PASSWORD' with your chosen local password.
--   2. Execute via psql:
--        psql -U postgres -f scripts/init-postgres.sql
--      Or run each statement interactively inside psql / pgAdmin.
-- ==============================================================================

-- 1. Create dedicated application role (skip or alter if role already exists):
-- CREATE ROLE veritext_guard_user WITH LOGIN PASSWORD 'CHANGE_ME_LOCAL_DB_PASSWORD';

-- 2. Create the fresh development database owned by the application role:
CREATE DATABASE veritext_guard_dev
    WITH
    ENCODING = 'UTF8'
    TEMPLATE = template0;

-- 3. Grant privileges on the fresh database:
-- ALTER DATABASE veritext_guard_dev OWNER TO veritext_guard_user;
-- GRANT ALL PRIVILEGES ON DATABASE veritext_guard_dev TO veritext_guard_user;
