-- ==============================================================================
-- VeriText Guard - V002 Seed Confirmed RBAC Roles
-- ==============================================================================
-- Idempotent seed script for the three approved roles:
--   - ROLE_STUDENT
--   - ROLE_FACULTY
--   - ROLE_ADMIN
--
-- Target database: veritext_guard_dev
-- ==============================================================================

INSERT INTO roles (role_id, role_name, description)
VALUES
    ('10000000-0000-4000-8000-000000000001', 'ROLE_STUDENT', 'Student self-check and submission role'),
    ('10000000-0000-4000-8000-000000000002', 'ROLE_FACULTY', 'Faculty and academic reviewer role (approval gated)'),
    ('10000000-0000-4000-8000-000000000003', 'ROLE_ADMIN', 'System administrator governance and audit role')
ON CONFLICT (role_name) DO NOTHING;
