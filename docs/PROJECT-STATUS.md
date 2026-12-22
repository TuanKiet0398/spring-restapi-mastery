# Project Status

> Last updated: 2026-12-23 | By: Claude | Session: Docs sync and initial commits
>
> AI: update this file at the end of every session when asked.
> Follow this exact format. Keep it concise — under 80 lines.

---

## Completed

- ✅ Foundation: exception classes, GlobalExceptionHandler, ApiResponse, security and JWT configuration
- ✅ Permission, Company, Role and User CRUD with pagination, sorting, tests and feature contexts
- ✅ Authentication: login, register, me, refresh-token rotation, logout (ADR-001)
- ✅ Permission-based authorization from the database (401/403)
- ✅ Image upload and static serving (ADR-002)
- ✅ Operations: request logging, CORS, auth rate limit, expired refresh-token cleanup job
- ✅ Flyway migrations V1 and V2; Hibernate only validates the schema
- ✅ 2026-12-23: fixed the broken import in AuthController, committed the code by feature, README synced with the code

## In Progress

_None._

## Deferred Issues

- **[P1]** Endpoints with no permission row are open to any logged-in user; with public registration, an unseeded
  database is fully exposed. Documented as a design trade-off; denying by default is recommended.
- **[P1]** Changing a user's password does not revoke their refresh tokens (valid for up to 3 days, renewable).
- **[P2]** `application.yml` holds a default JWT secret; running without the `prod` profile signs with a known key.
- **[P3]** `API_SPEC.md` does not document the 429 response of login, register and refresh.

## Warnings

- Deleting a Company or Role that users reference is rejected with 409; there is no reassign or cascade rule.
- A new endpoint needs a permission row, otherwise every logged-in user can call it.
- The build and tests need JDK 21; integration tests also need the MySQL database `hr_test`.
- 2026-12-23: 148 unit/controller tests passed on JDK 17 in a temporary copy with a one-line test change.
  `CustomUserDetailsServiceTest` and the four MySQL-backed test classes were not run.

## Next Tasks

1. **[P1]** Run the full test suite on JDK 21 with MySQL
2. **[P1]** Deny requests to endpoints that have no permission row (keep `/auth/me` open to logged-in users)
3. **[P1]** Revoke refresh tokens when a password changes
4. **[P2]** Remove the default JWT secret from `application.yml`
5. **[P3]** Document 429 in `API_SPEC.md`

## Milestones

- [x] Phase 0 — Foundation
- [x] Phase 1 — Permission and Company CRUD, service and controller tests, CONTEXT.md
- [x] Phase 2 — Role CRUD with permissions, CONTEXT.md
- [x] Phase 3 — User CRUD with company and roles, CONTEXT.md
- [x] Phase 4 — Authentication (login, register, me, JWT enforcement)
- [x] Phase 5 — Refresh token rotation, logout, full auth flow test (ADR-001)
- [x] Phase 6 — File upload, validation, static serving (ADR-002)
- [ ] Phase 6 — File upload integration test
- [x] Phase 7 — Permission-based authorization with 200/401/403 integration tests
- [ ] Phase 7 — 401/403 test cases for the Phase 1-3 endpoints
- [x] Phase 8 — Pagination, sorting, expired refresh-token cleanup job
- [ ] Phase 8 — Search / filter (if needed)
- [ ] Phase 8 — Full review (/review-pr) and final docs update
