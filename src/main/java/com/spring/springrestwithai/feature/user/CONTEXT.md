# User Feature Context

- Implements `/api/v1/users` CRUD according to `docs/API_SPEC.md` and the `users` / `user_role` schema.
- `User` has `ManyToOne Company` (`company_id`, nullable) and owns the `user_role` join table (`ManyToMany Role`).
- Passwords are 8..100 characters (same as registration) and BCrypt-hashed with the `PasswordEncoder` bean. On
  update, a null or blank password keeps the current hash; any other value is re-hashed.
- `avatar` is optional on create and update and must be a stored upload file name (`[A-Za-z0-9._-]{1,255}`).
  PUT replaces the whole record: omitted `age`, `gender`, `address`, `avatar`, `companyId` become null; only
  `email` and `password` keep their value when omitted.
- Email is unique. Create checks `existsByEmail`; update checks `existsByEmailAndIdNot` only when the email changes.
  Duplicates throw `DuplicateResourceException` (409). Update email is optional: null keeps the current one.
- `companyId` is optional; a provided ID must exist. `roleIds` is required (may be empty), duplicates are ignored,
  and missing IDs throw `ResourceNotFoundException` listing them. Update replaces the whole role list.
- Delete clears the user's roles (removing `user_role` rows) before deleting the user.
- `UserResponse` never contains the password; it nests company `{id, name}` and roles `[{id, name}]`.
- `UserController` also keeps the `GET /` hello endpoint, so routes use a `BASE_PATH` constant, not class-level mapping.
- Listing is paginated: the controller turns `page` (1-based), `size` (1..100) and `sort` (`field,asc|desc`, checked
  against its `SORTABLE_FIELDS`) into a `Pageable` with `dto/PageResponse.toPageable` (invalid -> 400), and the
  service returns `PageResponse` (`meta` + `result`).
- `open-in-view` is off, so responses are built inside the service transaction. `UserRepository.findAll(Pageable)`
  fetch-joins `company` only; `User.roles` is `@BatchSize(100)` (a collection fetch join would paginate in memory,
  HHH90003004). A page costs select + count + one roles select. `findById` fetches `company` and `roles`.
- `UserRepository.findByEmail` returns `Optional<User>`.
