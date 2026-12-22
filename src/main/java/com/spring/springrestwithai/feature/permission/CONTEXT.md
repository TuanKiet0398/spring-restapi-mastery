# Permission Feature Context

- Implements the permission CRUD endpoints documented in `docs/API_SPEC.md`.
- A permission describes one API route and HTTP method and belongs to a module.
- `(api_path, method)` is unique; duplicate create or update requests return HTTP 409.
- `PermissionService` owns validation of uniqueness and entity-to-response mapping.
- `/api/v1/permissions` is protected by the shared JWT security configuration.
- Role association through `permission_role` will be mapped when the Role feature is implemented; this feature does not
  expose role data.
- Table schema and audit columns follow `docs/DATABASE.md`.
- Listing is paginated: the controller turns `page` (1-based), `size` (1..100) and `sort` (`field,asc|desc`, checked
  against its `SORTABLE_FIELDS`) into a `Pageable` with `dto/PageResponse.toPageable` (invalid -> 400), and the
  service returns `PageResponse` (`meta` + `result`).
