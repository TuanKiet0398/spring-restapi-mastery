# Architecture

This document explains how the HR Management API is structured, how a request flows through the code, and why the
main design decisions were made. Endpoint contracts live in [API_SPEC.md](API_SPEC.md), the schema in
[DATABASE.md](DATABASE.md), coding conventions in [PROJECT-RULES.md](PROJECT-RULES.md), and per-module details in
each feature's `CONTEXT.md`.

---

## 1. System Context

A single stateless Spring Boot service in front of one MySQL database. Uploaded images are stored on the local
file system of the instance and served by the same service.

```mermaid
flowchart LR
    SPA[SPA / Browser] -- "JSON + Bearer token<br/>refresh_token cookie" --> API
    MOB[Mobile client] -- "JSON + Bearer token<br/>refreshToken in body" --> API
    API[Spring Boot API] -- JPA / JDBC --> DB[(MySQL)]
    API -- read / write --> FS[[Local disk<br/>uploads/]]
```

| Concern        | Choice                                                           |
|----------------|------------------------------------------------------------------|
| Runtime        | Java 21, Spring Boot 4 (Spring Framework 7, Spring Security 7)   |
| Persistence    | Spring Data JPA (Hibernate), MySQL 8; schema via Flyway migrations |
| Authentication | OAuth2 Resource Server with HS256 JWT (Nimbus), BCrypt passwords |
| API docs       | springdoc-openapi (Swagger UI)                                   |

---

## 2. Components

```mermaid
flowchart TB
    subgraph Web
        SEC[SecurityFilterChain<br/>config/SecurityConfig]
        CTRL[Feature controllers]
        EH[exception/GlobalExceptionHandler]
    end
    subgraph Security
        CONV[JwtAuthenticationConverter<br/>config/JwtConfig]
        PAM[security/PermissionAuthorizationManager]
        UDS[security/CustomUserDetailsService]
    end
    subgraph Features
        AUTH[auth]
        USER[user]
        COMP[company]
        ROLE[role]
        PERM[permission]
        FILE[file]
    end
    SEC --> CONV
    SEC --> PAM
    SEC --> CTRL
    CTRL --> AUTH & USER & COMP & ROLE & PERM & FILE
    CTRL -. exceptions .-> EH
    AUTH --> UDS
    PAM --> PERM
```

| Package                      | Responsibility                                                               |
|------------------------------|------------------------------------------------------------------------------|
| `config/`                    | Security chain, JWT encoder/decoder/converter, upload serving, OpenAPI, seed |
| `security/`                  | Load a user and roles for login; decide access per request                   |
| `exception/`, `dto/`         | Error mapping and the shared `ApiResponse` envelope                          |
| `feature/auth`               | Login, register, refresh, logout, current user; token issuing and revocation |
| `feature/user`               | User CRUD with company and role assignment                                   |
| `feature/company`            | Company CRUD                                                                 |
| `feature/role`               | Role CRUD with permission assignment                                         |
| `feature/permission`         | Permission CRUD (API path + HTTP method)                                     |
| `feature/file`               | Image upload to the local file system                                        |

### Feature dependencies

Dependencies point one way; there are no cycles.

```mermaid
flowchart LR
    role --> permission
    user --> role
    user --> company
    auth --> user
    auth --> role
    file
```

`file` depends on no other feature: an upload returns a file name that the client later sends to the user or
company update endpoint (see [ADR-002](decisions/002-file-upload-strategy.md)).

---

## 3. Request Processing Workflow

Every request passes the same pipeline. Each feature follows the layering
`Controller → Service (interface + impl) → Repository → Entity`, with request/response DTOs as Java records.

```mermaid
flowchart TD
    REQ[HTTP request] --> RLF[RequestLoggingFilter<br/>requestId → MDC + X-Request-Id]
    RLF --> PUB{Public path?}
    PUB -- yes --> DISP
    PUB -- no --> BEARER[BearerTokenAuthenticationFilter]
    BEARER --> DEC[JwtDecoder<br/>verify HS256 signature + exp]
    DEC -- invalid / missing --> E401[401 ApiResponse<br/>unauthorizedEntryPoint]
    DEC -- valid --> CONV[JwtAuthenticationConverter<br/>roles claim → authorities]
    CONV --> UMDC[AuthenticatedUserMdcFilter<br/>uid claim → MDC]
    UMDC --> AUTHZ[AuthorizationFilter<br/>PermissionAuthorizationManager]
    AUTHZ -- denied --> E403[403 ApiResponse<br/>forbiddenHandler]
    AUTHZ -- granted --> DISP[DispatcherServlet]
    DISP --> CTRL["Controller<br/>#64;Valid request DTO"]
    CTRL --> SVC["Service<br/>#64;Transactional, business rules,<br/>Entity ↔ DTO"]
    SVC --> REPO[Repository<br/>Spring Data JPA]
    REPO --> DB[(MySQL)]
    SVC --> RESP[Response DTO]
    RESP --> WRAP[ApiResponse envelope] --> OUT[HTTP response<br/>+ access log line]
    CTRL -. exception .-> GEH[GlobalExceptionHandler] --> OUT
```

Rules that keep the layers clean:

- Controllers only bind, validate, call one service method, and wrap the result; they never hold business logic.
- Services never see HTTP types. Request metadata that must be persisted (user agent, IP) is passed as a plain
  record (`feature/auth/dto/ClientInfo`).
- Entities never leave the service layer; every response is a DTO built by `fromEntity(...)`.
- Write methods are `@Transactional`; services default to read-only transactions where the class declares it.

### Error model

All responses, including errors, use the `ApiResponse` envelope (`dto/ApiResponse`). Mapping lives in
`exception/GlobalExceptionHandler` (application errors) and `config/SecurityConfig` (401/403 raised before a
controller runs).

| Source                                                   | Status |
|----------------------------------------------------------|--------|
| Bean validation, malformed body, missing part, bad param | 400    |
| `InvalidRequestException` (business rule)                | 400    |
| Missing/invalid/expired access token, bad credentials    | 401    |
| Authenticated but no matching permission                 | 403    |
| `ResourceNotFoundException`                              | 404    |
| `DuplicateResourceException`                             | 409    |
| Upload above the servlet limit                           | 413    |
| Any other exception (logged, generic message)            | 500    |

---

## 4. Data Model

Full column definitions: [DATABASE.md](DATABASE.md). Entities live in their feature packages.

```mermaid
erDiagram
    COMPANIES ||--o{ USERS : employs
    USERS }o--o{ ROLES : "user_role"
    ROLES }o--o{ PERMISSIONS : "permission_role"
    USERS ||--o{ REFRESH_TOKENS : owns

    USERS {
        bigint id PK
        varchar email UK
        varchar password "BCrypt hash"
        varchar gender "MALE | FEMALE | OTHER"
        bigint company_id FK "nullable"
    }
    ROLES {
        bigint id PK
        varchar name
    }
    PERMISSIONS {
        bigint id PK
        varchar api_path "supports {id}"
        varchar method
        varchar module
    }
    REFRESH_TOKENS {
        bigint id PK
        varchar token UK "SHA-256 hash"
        bigint user_id FK "ON DELETE CASCADE"
        datetime expires_at
        boolean revoked
    }
    COMPANIES {
        bigint id PK
        varchar name
    }
```

Persistence conventions:

- The schema is owned by Flyway migrations in `src/main/resources/db/migration`; Hibernate only validates it
  (`ddl-auto: validate`) and the app refuses to start on a mismatch. Every entity change needs a new migration;
  see [DATABASE.md](DATABASE.md).
- `spring.jpa.open-in-view` is off: every association a response needs is loaded inside the service transaction.
  List queries avoid N+1 with `@EntityGraph` on to-one associations and `@BatchSize` on collections (a fetch join
  on a collection would force Hibernate to paginate in memory).
- `createdAt` / `updatedAt` are set by `@PrePersist` / `@PreUpdate` callbacks and have no setters.
- `User` owns `user_role` and `Role` owns `permission_role`; deleting a user or role clears its join rows through
  JPA. `refresh_tokens.user_id` cascades in the database, so deleting a user removes its tokens.
- `permissions (api_path, method)` and `users.email` are unique; services check them first to return 409.

---

## 5. Security Design

### Tokens

| Token         | Format                              | Lifetime                  | Stored                          |
|---------------|-------------------------------------|---------------------------|---------------------------------|
| Access token  | JWT, HS256; claims `sub`, `uid`, `roles` | `jwt.access-token-expiration` (15 min) | Client only             |
| Refresh token | 32 random bytes, Base64URL (opaque) | `jwt.refresh-token-expiration` (3 days) | SHA-256 hash in `refresh_tokens` |

- `sub` is the user's email, `uid` the user id (used for logging), `roles` holds `ROLE_{name}` values. `config/JwtConfig#jwtAuthenticationConverter`
  maps the claim to authorities without adding a prefix; `JwtConfigTest` locks that convention.
- Issuing, rotation and revocation are implemented in `feature/auth/TokenProvider`.
- Delivery to clients (cookie for SPA, body for mobile) follows [ADR-001](decisions/001-refresh-token-strategy.md).

### Login

```mermaid
sequenceDiagram
    autonumber
    actor C as Client
    participant AC as AuthController
    participant AS as AuthServiceImpl
    participant AM as AuthenticationManager
    participant UDS as CustomUserDetailsService
    participant TP as TokenProvider
    participant DB as MySQL

    C->>AC: POST /api/v1/auth/login {email, password}
    AC->>AS: login(request, ClientInfo)
    AS->>AM: authenticate(email, password)
    AM->>UDS: loadUserByUsername(email)
    UDS->>DB: user + roles
    AM-->>AS: Authentication (BCrypt verified)
    AS->>TP: issue(email, ClientInfo)
    TP->>DB: INSERT refresh_tokens (hash, expires_at, device, ip)
    TP-->>AS: accessToken (JWT) + refreshToken (raw)
    AS-->>AC: TokenResponse
    AC-->>C: 200 {accessToken, refreshToken} + Set-Cookie refresh_token (HttpOnly)
    Note over AS,AM: wrong password → BadCredentialsException → 401
```

### Authenticated request and authorization

```mermaid
sequenceDiagram
    autonumber
    actor C as Client
    participant F as Security filters
    participant PAM as PermissionAuthorizationManager
    participant DB as MySQL
    participant CT as Controller

    C->>F: GET /api/v1/users  (Authorization: Bearer JWT)
    F->>F: verify signature + expiry, roles → authorities
    F->>PAM: authorize(authentication, request)
    PAM->>DB: permissions for method GET (+ their roles)
    PAM->>PAM: match api_path patterns against /api/v1/users
    alt no permission matches the endpoint
        PAM-->>F: granted (authentication is enough)
    else a caller role holds a matching permission
        PAM-->>F: granted
    else matching permission, caller lacks it
        PAM-->>F: denied → 403
    end
    F->>CT: dispatch
    CT-->>C: 200 ApiResponse
```

Authorization rules:

- Public: `POST /api/v1/auth/{login,register,refresh,logout}`, `GET /uploads/**`, `/`, Swagger (disabled in the
  `prod` profile). Everything else needs a valid access token.
- `POST` login, register and refresh are rate limited per client IP (`app.rate-limit.auth-requests-per-minute`,
  default 20) by `security/AuthRateLimitFilter`; over the limit returns 429 with `Retry-After`. The counter is in
  memory, so the limit is per instance.
- Browsers may call the API only from `app.cors.allowed-origins` (`config/CorsConfig`), with credentials so the
  `refresh_token` cookie works cross-origin.
- In the `prod` profile `jwt.secret` has no default and `JwtConfig` rejects secrets shorter than 32 bytes, so a
  missing or weak key stops the application instead of signing tokens with a known value.
- Role names are unique (database constraint and service check), because authorization matches roles by name.
- Role → permission data drives access, so an administrator changes access through the role API without a deploy.
- Changing a role's permissions takes effect on the next request. Changing a user's roles takes effect after the
  user logs in or refreshes, because roles travel inside the access token.
- An endpoint with no matching permission row only requires authentication; new endpoints need a permission row.
- Checks are per endpoint. Ownership rules ("only my own profile") are not implemented.

### Refresh (rotation)

```mermaid
sequenceDiagram
    autonumber
    actor C as Client
    participant AC as AuthController
    participant TP as TokenProvider
    participant DB as MySQL

    C->>AC: POST /api/v1/auth/refresh (cookie refresh_token, else body refreshToken)
    AC->>TP: rotate(rawToken, ClientInfo)
    TP->>DB: UPDATE revoked=true WHERE hash=SHA-256(rawToken) AND revoked=false AND expires_at > now
    alt 0 rows updated (unknown, revoked, expired, or another request won the race)
        TP-->>C: 401
    else exactly 1 row updated
        TP->>DB: load token owner
        TP->>DB: INSERT new refresh token
        TP-->>AC: new accessToken + refreshToken
        AC-->>C: 200 + new Set-Cookie
    end
```

### Logout

```mermaid
sequenceDiagram
    autonumber
    actor C as Client
    participant AC as AuthController
    participant TP as TokenProvider
    participant DB as MySQL

    C->>AC: POST /api/v1/auth/logout
    alt refresh token in cookie or body
        AC->>TP: revoke(rawToken)
        TP->>DB: mark that token revoked
    else only Authorization: Bearer
        AC->>TP: revokeAll(email from JWT)
        TP->>DB: revoke every active token of the user
    end
    AC-->>C: 200 + Set-Cookie clears refresh_token (Max-Age=0)
```

The access token stays valid until it expires (at most 15 minutes); there is no access-token blacklist.

### Registration

`POST /api/v1/auth/register` delegates to `UserService.create`, reusing the email uniqueness check (409) and
BCrypt hashing. The new user gets the `USER` role when that role exists and no company. Passwords need at least
8 characters here, while admin-created users (`POST /api/v1/users`) accept 6.

---

## 6. File Upload Workflow

```mermaid
sequenceDiagram
    autonumber
    actor C as Client
    participant FC as FileController
    participant FS as FileServiceImpl
    participant D as Local disk

    C->>FC: POST /api/v1/files (multipart: file, folder)
    FC->>FS: store(file, folder)
    FS->>FS: folder whitelist → sanitize name → extension whitelist → size ≤ 5 MB
    FS->>FS: resolve {base-dir}/{folder}/{millis}_{name}, normalize, prefix check
    FS->>D: write (never overwrite, collision → 409)
    FS-->>C: 201 {fileName, folder, fileUrl, size, uploadedAt}
    C->>C: send fileName as avatar/logo in PUT /users or PUT /companies
    C->>FC: GET /uploads/{folder}/{fileName} (public, served by config/UploadConfig)
```

The servlet multipart limit (6 MB) sits above the business limit (5 MB) so oversize files get a 400 with a clear
message; only requests above 6 MB get 413. Details: [ADR-002](decisions/002-file-upload-strategy.md) and
`feature/file/CONTEXT.md`.

---

## 7. Concurrency

Each request runs in its own database transaction (Spring `@Transactional`, MySQL InnoDB default isolation
`REPEATABLE READ`). Three race conditions are handled explicitly:

| Race                                                         | Handling                                                                                       | Result for the loser |
|--------------------------------------------------------------|------------------------------------------------------------------------------------------------|----------------------|
| Two requests create the same unique value (user email, permission path + method) | The service pre-check can be passed by both; the database unique constraint rejects the second insert. `DataIntegrityViolationException` is mapped to 409. The same handler covers deleting a row still referenced by a foreign key. | 409 |
| Two requests update the same user, company, role or permission | Optimistic locking: each of these entities has a `@Version` column. The second commit fails with `ObjectOptimisticLockingFailureException`, mapped to 409. | 409 |
| Two requests rotate the same refresh token (for example two browser tabs) | `RefreshTokenRepository#revokeIfUsable` is a single conditional `UPDATE`; only the request that changes exactly one row gets a new token pair. | 401 |

```mermaid
sequenceDiagram
    autonumber
    participant A as Request A
    participant B as Request B
    participant DB as MySQL
    A->>DB: SELECT user id=2 (version 5)
    B->>DB: SELECT user id=2 (version 5)
    A->>DB: UPDATE ... SET version=6 WHERE id=2 AND version=5
    DB-->>A: 1 row, commit
    B->>DB: UPDATE ... SET version=6 WHERE id=2 AND version=5
    DB-->>B: 0 rows
    B-->>B: ObjectOptimisticLockingFailureException → 409
```

Scope of the version check: the version is read and checked inside one request, so it protects against
overlapping writes, not against a client that edits a stale copy for minutes. Closing that gap requires clients to
send the version they read (body field or `If-Match`), which would change the API contract; it is not done.

---

## 8. Logging

| Element            | Implementation                                                                                         |
|--------------------|--------------------------------------------------------------------------------------------------------|
| Request id         | `logging/RequestLoggingFilter` runs before Spring Security, reuses a safe `X-Request-Id` (≤ 64 chars of `[A-Za-z0-9._-]`) or generates a UUID, puts it in the MDC as `requestId` and returns it in the response header. |
| Caller             | `logging/AuthenticatedUserMdcFilter`, inside the security chain after bearer authentication, puts the `uid` token claim in the MDC as `userId`. Emails are never logged. |
| Access log         | One line per request on the `http.access` logger: method, path, status, duration. Swagger resources are skipped. |
| Audit events       | Service-level `INFO` lines with ids only: tokens issued, refresh rejected, logout revocations, failed login, user registered/created/updated/deleted, role created/updated/deleted with permission ids. |
| Errors             | `GlobalExceptionHandler` logs client errors at `WARN` and unexpected exceptions at `ERROR` with the stack trace; clients get a generic message. |
| Format (default)   | Spring Boot console pattern with `logging.pattern.correlation` = `[requestId] [uid:userId]`; SQL at `DEBUG` (`org.hibernate.SQL`). |
| Format (`prod`)    | `application-prod.yml`: ECS JSON on console and file (MDC keys become fields), rolling file `logs/app.log` (10 MB, 14 days, 1 GB cap), SQL logging off. |

A single request can be traced end to end by searching for its `X-Request-Id` value.

---

## 9. Design Decisions

| Decision                                          | Why                                                                                  | Trade-off accepted                                             | Reference |
|---------------------------------------------------|--------------------------------------------------------------------------------------|----------------------------------------------------------------|-----------|
| Stateless JWT access tokens (15 min)              | No server session; any instance can verify                                           | Logout cannot revoke an access token before it expires         | `config/JwtConfig` |
| Opaque refresh token, hash stored, rotated        | Revocation needs a DB lookup anyway, so signing adds nothing; a DB leak exposes no usable token | One DB write per refresh                         | `feature/auth/TokenProvider` |
| Refresh token via cookie (SPA) and body (mobile)  | HttpOnly cookie keeps it away from JavaScript; mobile has no cookie jar              | Two input paths to test                                        | [ADR-001](decisions/001-refresh-token-strategy.md) |
| Authorization from `permissions` data, not code   | Access changes without redeploying                                                   | One query per protected request; unmapped endpoints are open to any logged-in user | `security/PermissionAuthorizationManager` |
| Roles inside the access token                     | No user lookup per request                                                           | Role changes apply after re-login or refresh                   | `feature/auth/TokenProvider` |
| Upload returns a file name; entity update is separate | Upload module has no dependency on user/company                                  | Orphan files when an image is replaced                         | [ADR-002](decisions/002-file-upload-strategy.md) |
| Local file storage                                | No external service or credentials                                                   | Single instance only, separate backup                          | [ADR-002](decisions/002-file-upload-strategy.md) |
| Optimistic locking (`@Version`) over row locks     | No lock held across requests; conflicts are rare in admin CRUD | Loser must retry; stale client copies are not detected | Section 7 |
| Flyway migrations, Hibernate `validate`           | Reviewed, versioned schema changes; dev and fresh databases end up identical        | Every entity change needs a hand-written migration             | `db/migration`, [DATABASE.md](DATABASE.md) |
| One `ApiResponse` envelope for success and error  | Clients parse a single shape                                                         | Framework 401/403 need custom handlers                         | `dto/ApiResponse` |

---

## 10. Known Limitations

- Single instance: uploaded files live on one machine's disk.
- Deleting a company or role still referenced by users is rejected with 409; there is no reassign or cascade rule.
- Reusing a revoked refresh token is rejected but not treated as theft (the token family is not revoked).
- Rate limiting and the permission lookup are per instance and uncached; several instances need a shared store.
- `PUT` replaces the whole record: omitted optional fields become null (except `email` / `password` on users).
- Expired refresh tokens are deleted by a nightly job (`app.refresh-token-cleanup.cron`), not immediately.
