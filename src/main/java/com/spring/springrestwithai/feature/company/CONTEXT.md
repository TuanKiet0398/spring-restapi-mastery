# Company Feature Context

Company CRUD is exposed at `/api/v1/companies` and uses the existing `companies` schema documented in
`docs/DATABASE.md`.

- `Company` stores name, description, address, logo, and audit timestamps.
- `CompanyService` owns CRUD operations; the controller returns `ApiResponse` wrappers and never exposes the entity.
- Create and update validate a nonblank company name. Update accepts the company ID in the request body, matching the
  API specification and the Permission feature convention.
- Listing is paginated: the controller turns `page` (1-based), `size` (1..100) and `sort` (`field,asc|desc`, checked
  against its `SORTABLE_FIELDS`) into a `Pageable` with `dto/PageResponse.toPageable` (invalid -> 400), and the
  service returns `PageResponse` (`meta` + `result`).
