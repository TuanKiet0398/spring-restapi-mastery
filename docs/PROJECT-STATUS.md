# Project Status

> Last updated: 2026-12-22 | By: Codex | Session: Role CRUD
>
> AI: update this file at the end of every session when asked.
> Follow this exact format. Keep it concise — under 80 lines.

---

## Completed

- ✅ Permission CRUD endpoints, validation, duplicate-route conflict handling, and tests
- ✅ Company CRUD endpoints, request validation, service/controller tests, and feature context
- ✅ Role CRUD endpoints, permission associations, replace-on-update behavior, and feature context
- ✅ Project skeleton (Spring Boot 4, Maven, application.yml)
- ✅ Documentation setup (CLAUDE.md, PROJECT-RULES, ARCHITECTURE, DATABASE, API_SPEC)
- ✅ ADR-001: Refresh token strategy decided (Cookie + Body)
- ✅ ADR-002: File upload strategy decided (Local Storage + Static Resource Serving)
- ✅ AI workflow setup (.claude/commands/)

## In Progress

_Nothing yet — starting Phase 0._

## Deferred Issues

_None._

## Warnings

- Deleting a Company or Role that users reference is rejected with 409; there is no reassign or cascade rule.

## Next Tasks

1. **[P0]** Base exception classes (AppException, ResourceNotFoundException, InvalidRequestException)
2. **[P0]** GlobalExceptionHandler (@RestControllerAdvice)
3. **[P0]** ApiResponse wrapper (record)
4. **[P0]** SecurityConfig cơ bản (permitAll tạm — chưa bật JWT)
5. **[P0]** JwtConfig (JwtEncoder, JwtDecoder — chuẩn bị sẵn, chưa enforce)

## Milestones

### Phase 0 — Foundation

- [ ] Base exception classes (AppException, ResourceNotFoundException, InvalidRequestException)
- [ ] GlobalExceptionHandler
- [ ] ApiResponse wrapper
- [ ] SecurityConfig (permitAll tạm thời)
- [ ] JwtConfig (JwtEncoder, JwtDecoder — chuẩn bị sẵn)

### Phase 1 — Independent Entities

- [x] Permission CRUD + unit test + integration test + CONTEXT.md
- [x] Company CRUD + unit test + integration test + CONTEXT.md

### Phase 2 — Role (depends on Permission)

- [x] Role CRUD + ManyToMany Permission + CONTEXT.md

### Phase 3 — User (depends on Role + Company)

- [x] User CRUD + ManyToOne Company + ManyToMany Role + test + CONTEXT.md

### Phase 4 — Authentication

- [x] CustomUserDetailsService (loads roles from user_role as ROLE_{name})
- [x] POST /api/v1/auth/login + POST /api/v1/auth/register + test
- [x] Enable JWT enforce in SecurityConfig (roles claim → authorities, JSON 401)
- [x] GET /api/v1/auth/me + test
- [x] Role-based authorization from permissions/permission_role (403) + test

### Phase 5 — Refresh Token (ADR-001)

- [x] RefreshToken entity + repository
- [x] POST /api/v1/auth/refresh (cookie SPA + body mobile, rotation)
- [x] POST /api/v1/auth/logout (revoke + clear cookie)
- [ ] Full auth flow test

### Phase 6 — File Upload (ADR-002)

- [x] FileService + POST /api/v1/files (multipart/form-data) + test + CONTEXT.md
- [x] File validation (folder, extension, size, name sanitize, path traversal)
- [x] Static serving at /uploads/**
- [ ] Integration test

### Phase 7 — RBAC (Permission-based Authorization)

- [ ] Middleware: match request (path + method) → Permission → Role
- [ ] Integrate into SecurityFilterChain
- [ ] Test: 200 (authorized) + 403 (forbidden)
- [ ] Add 401/403 test cases to Phase 1-3 endpoints

### Phase 8 — Polish

- [ ] Pagination + sorting for all list endpoints
- [ ] Search / filter (if needed)
- [ ] Scheduled job: cleanup expired refresh tokens
- [ ] Full review (/review-pr) + final docs update
