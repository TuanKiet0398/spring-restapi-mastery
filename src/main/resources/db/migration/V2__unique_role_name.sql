-- Role names identify roles in JWT "roles" claims and permission checks, so they must be unique.
ALTER TABLE roles ADD CONSTRAINT uk_roles_name UNIQUE (name);
