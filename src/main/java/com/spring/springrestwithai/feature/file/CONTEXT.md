# File Feature Context

- Implements `POST /api/v1/files` (multipart `file` + `folder`) per ADR-002 and `docs/API_SPEC.md`.
- Settings come from `app.upload.*` in `application.yml`, bound to `config/UploadProperties`.
  `base-dir` defaults to `uploads` (relative to the working directory) and can be overridden with `UPLOAD_BASE_DIR`.
- `FileServiceImpl` owns all validation, in order: non-empty file, folder whitelist, name sanitize, extension
  whitelist (case-insensitive, last dot), size <= `max-size`, then a normalize + prefix check on the target path.
- Sanitize keeps only the last path segment (handles `/` and `\`), replaces characters outside `[A-Za-z0-9._-]`
  with `_`, and truncates to 100 characters while keeping the extension.
- Stored as `{base-dir}/{folder}/{epochMillis}_{sanitizedName}`. Writes never overwrite: a name collision
  returns 409.
- The servlet multipart limit (6 MB file / 7 MB request) sits above the 5 MB business limit so oversize files get
  a 400 with a clear message; only requests above 6 MB get 413.
- `config/UploadConfig` serves `/uploads/**` from `base-dir`; `SecurityConfig` permits `/uploads/**`.
- The upload only returns `fileName`; clients then send it as `avatar` / `logo` via `PUT /users` or `PUT /companies`.
  Old files are not deleted when an avatar or logo changes.
- Validation checks the extension only, not file content. Spring Security sends `X-Content-Type-Options: nosniff`.
