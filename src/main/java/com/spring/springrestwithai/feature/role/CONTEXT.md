# Role Feature Context

- Implements `/api/v1/roles` CRUD according to `docs/API_SPEC.md` and the `roles` / `permission_role` schema.
- `Role` owns the `permission_role` join table; `Permission.roles` is the inverse side.
- Create and update load all requested permissions from `PermissionRepository` and reject missing IDs with `ResourceNotFoundException`.
- Update replaces the complete permission collection, including allowing an empty list to clear all associations.
- Deleting a role lets JPA clear its join-table rows. No cascade removes Permission entities.
- Role responses include permission id, name, apiPath, method, and module.
- Role names are unique (`unique = true` on the column plus a DB constraint): authorization matches roles by name, so
  a duplicate would merge permissions. Create checks `existsByName`, update `existsByNameAndIdNot`; both throw
  `DuplicateResourceException` (409).
- Listing is paginated: the controller turns `page` (1-based), `size` (1..100) and `sort` (`field,asc|desc`, checked
  against its `SORTABLE_FIELDS`) into a `Pageable` with `dto/PageResponse.toPageable` (invalid -> 400), and the
  service returns `PageResponse` (`meta` + `result`).
- `Role.permissions` is `@BatchSize(100)` so a page loads all permissions in one query; `findById` uses an
  `@EntityGraph` on `permissions`.
