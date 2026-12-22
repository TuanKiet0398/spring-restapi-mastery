# HR Management REST API

REST API for managing users, companies, roles and permissions, with JWT authentication, refresh-token rotation,
database-driven role-based authorization and image upload.

![Java](https://img.shields.io/badge/Java-21-blue) ![Spring Boot](https://img.shields.io/badge/Spring%20Boot-4.0-brightgreen)
![MySQL](https://img.shields.io/badge/MySQL-8.4-orange)

---

## Contents

- [Features](#features)
- [Tech Stack](#tech-stack)
- [Architecture](#architecture)
- [Getting Started](#getting-started)
- [Configuration](#configuration)
- [API Overview](#api-overview)
- [Project Structure](#project-structure)
- [Testing](#testing)
- [Running in Production](#running-in-production)
- [Troubleshooting](#troubleshooting)
- [Documentation](#documentation)

---

## Features

- **Authentication**: login, registration, logout and current-user endpoints; short-lived JWT access tokens and
  rotating refresh tokens (HttpOnly cookie for browsers, request body for mobile).
- **Authorization**: each permission is an API path + HTTP method assigned to roles; access is decided per request
  from the database, so permissions change without a deploy.
- **CRUD** for users (with company and roles), companies, roles (with permissions) and permissions.
- **Image upload** for avatars and logos with whitelist validation and path-traversal protection.
- **Uniform responses**: every success and error uses the same `ApiResponse` JSON envelope.
- **OpenAPI / Swagger UI** with bearer-token authorization.
- **Seed data** for a ready-to-use set of roles, permissions, companies and accounts.

## Tech Stack

| Layer       | Technology                                                    |
|-------------|---------------------------------------------------------------|
| Language    | Java 21                                                       |
| Framework   | Spring Boot 4.0 (Spring Framework 7)                          |
| Security    | Spring Security 7, OAuth2 Resource Server (HS256 JWT), BCrypt |
| Persistence | Spring Data JPA / Hibernate, Flyway, MySQL 8.4                |
| Validation  | Jakarta Bean Validation                                       |
| API docs    | springdoc-openapi                                             |
| Build       | Maven (wrapper included)                                      |
| Tests       | JUnit, Mockito, MockMvc, MySQL integration tests              |

Exact versions: [pom.xml](pom.xml).

## Architecture

```mermaid
flowchart LR
    C[Client] -->|Bearer access token| SEC

    subgraph API[Spring Boot API]
        SEC[Security filter chain<br/>JWT verify → roles → permission check]
        CTRL[Controllers<br/>validation + ApiResponse]
        SVC[Services<br/>business rules, transactions]
        REPO[Repositories<br/>Spring Data JPA]
        EH[GlobalExceptionHandler]
        SEC --> CTRL --> SVC --> REPO
        CTRL -.-> EH
    end

    REPO --> DB[(MySQL)]
    SVC --> FS[[uploads/]]
    SEC -. 401 / 403 .-> C
```

Each business feature is a self-contained package (`controller → service interface + impl → repository → entity`,
DTOs as records). The request workflow, sequence diagrams for login, refresh, logout, authorization and upload, the
data model and the design-decision table are in **[docs/ARCHITECTURE.md](docs/ARCHITECTURE.md)**.

## Getting Started

### Prerequisites

- JDK 21
- Docker (for MySQL)

### 1. Start MySQL

The application expects MySQL on **port 3307**, database `springboot`:

```bash
docker run -d --name springboot-mysql \
  -p 3307:3306 \
  -e MYSQL_ROOT_PASSWORD=<root-password> \
  -e MYSQL_DATABASE=springboot \
  -e MYSQL_USER=springboot \
  -e MYSQL_PASSWORD=<app-password> \
  -v springboot_mysql_data:/var/lib/mysql \
  mysql:8.4 --character-set-server=utf8mb4 --collation-server=utf8mb4_unicode_ci
```

### 2. Configure

Export the database password and a JWT secret; neither has a default, so the application does not start without them
(see [Configuration](#configuration)):

```bash
export DB_PASSWORD=<app-password>
export JWT_SECRET=<random string of at least 32 bytes>
export JWT_COOKIE_SECURE=false   # only for plain-HTTP local development
```

**Seed the database on the first start:** export `SEED_PASSWORD` (at least 8 characters, used by every seeded account)
and set `app.seed-data: true` in
[application.yml](src/main/resources/application.yml). It creates the permissions, the roles (`SUPER_ADMIN`, `HR`,
`MANAGER`, `USER`), sample companies and one account per role. The seeder runs only while the `users` table is empty; the
accounts it creates are defined in [DatabaseSeeder](src/main/java/com/spring/springrestwithai/config/DatabaseSeeder.java).

> **Warning:** an endpoint with no matching row in `permissions` is open to every logged-in user, and registration is
> public. On an unseeded database anyone can register and then manage users, roles and companies. Do not expose the
> API before the permissions exist.

### 3. Run

Run from **this directory** (the one containing `pom.xml`); the upload directory is resolved relative to it.

```bash
./mvnw spring-boot:run          # Windows: mvnw.cmd spring-boot:run
```

Flyway creates or migrates the schema on start-up from
[`db/migration`](src/main/resources/db/migration); Hibernate only validates it. See [DATABASE.md](docs/DATABASE.md#migrations)
for adding a migration.

### 4. Try it

1. Open Swagger UI at `http://localhost:8080/swagger-ui/index.html`.
2. Call `POST /api/v1/auth/login` and copy `data.accessToken`.
3. Click **Authorize**, paste the token, and call any endpoint.

```bash
curl -X POST http://localhost:8080/api/v1/auth/login \
  -H 'Content-Type: application/json' \
  -d '{"email":"<email>","password":"<password>"}'

curl http://localhost:8080/api/v1/auth/me -H "Authorization: Bearer <accessToken>"
```

## Configuration

Defaults live in [application.yml](src/main/resources/application.yml); the test profile overrides them in
[application-test.yml](src/main/resources/application-test.yml).

| Environment variable | Property                       | Purpose                                     | Default                                   |
|----------------------|--------------------------------|---------------------------------------------|-------------------------------------------|
| `DB_URL`             | `spring.datasource.url`        | JDBC URL                                    | `localhost:3307/springboot`               |
| `DB_USERNAME`        | `spring.datasource.username`   | Database user                               | `springboot`                              |
| `DB_PASSWORD`        | `spring.datasource.password`   | Database password                           | none, required                            |
| `JWT_SECRET`         | `jwt.secret`                   | HS256 signing key, at least 32 bytes        | none, required (startup fails without it) |
| `JWT_COOKIE_SECURE`  | `jwt.cookie-secure`            | `Secure` flag on the `refresh_token` cookie | `true`                                    |
| `UPLOAD_BASE_DIR`    | `app.upload.base-dir`          | Upload root directory                       | `uploads` (relative)                      |
| –                    | `jwt.access-token-expiration`  | Access-token lifetime, seconds              | `900`                                     |
| –                    | `jwt.refresh-token-expiration` | Refresh-token lifetime, seconds             | `259200`                                  |
| –                    | `app.upload.*`                 | Size limit, allowed extensions and folders  | 5 MB, images, `avatars` / `logos`         |
| –                    | `app.seed-data`                | Seed sample data on an empty database       | `false`                                   |
| `SEED_PASSWORD`      | `app.seed-password`            | Password of the seeded accounts, at least 8 characters | none, required when seeding |
| `SPRING_PROFILES_ACTIVE` | –                          | `prod`: JSON (ECS) logs on console and file, no SQL logging | none (readable console logs, SQL at `DEBUG`) |
| `LOG_FILE`           | `logging.file.name`            | Log file path in the `prod` profile         | `logs/app.log`                            |
| `CORS_ALLOWED_ORIGINS` | `app.cors.allowed-origins`   | Browser origins allowed to call the API (comma-separated) | `http://localhost:3000,http://localhost:5173` |
| `AUTH_RATE_LIMIT_PER_MINUTE` | `app.rate-limit.auth-requests-per-minute` | Max login/register/refresh POSTs per IP per minute | `20` |
| –                    | `app.refresh-token-cleanup.cron` | When expired refresh tokens are deleted   | `0 0 3 * * *` (03:00 daily)               |

Every log line carries the request id and the caller's user id; send `X-Request-Id` to choose the id, it is echoed
in the response. Logging and concurrency design: [docs/ARCHITECTURE.md](docs/ARCHITECTURE.md#7-concurrency).

## API Overview

Base path `/api/v1`. Full contract with request and response bodies: **[docs/API_SPEC.md](docs/API_SPEC.md)**.

| Group       | Endpoints                                                             | Access                 |
|-------------|-----------------------------------------------------------------------|------------------------|
| Auth        | `POST /auth/login`, `/auth/register`, `/auth/refresh`, `/auth/logout` | Public                 |
| Auth        | `GET /auth/me`                                                        | Any authenticated user |
| Users       | `GET` `POST` `PUT /users`, `GET` `DELETE /users/{id}`                 | Permission-based       |
| Companies   | `GET` `POST` `PUT /companies`, `GET` `DELETE /companies/{id}`         | Permission-based       |
| Roles       | `GET` `POST` `PUT /roles`, `GET` `DELETE /roles/{id}`                 | Permission-based       |
| Permissions | `GET` `POST` `PUT /permissions`, `GET` `DELETE /permissions/{id}`     | Permission-based       |
| Files       | `POST /files` (multipart)                                             | Permission-based       |
| Static      | `GET /uploads/{folder}/{fileName}` (outside `/api/v1`)                | Public                 |

Status codes: `401` for a missing, invalid or expired access token or bad credentials; `403` when the caller is
authenticated but none of their roles holds the endpoint's permission; `409` for a duplicate, a row still
referenced by others, or a concurrent update of the same record; `429` with `Retry-After` when an IP exceeds the
login/register/refresh rate limit. Every response uses the envelope
`{ statusCode, message, data | error, details }`.

List endpoints (`GET /users`, `/companies`, `/roles`, `/permissions`) are paginated: `page` (from 1, default 1),
`size` (1 to 100, default 10) and `sort` (`field,asc|desc`, default `id,asc`). `data` contains
`meta { page, pageSize, pages, total }` and `result`.

## Project Structure

```
src/main/java/com/spring/springrestwithai/
├── config/         security chain, JWT, CORS, scheduling, upload serving, OpenAPI, seeder
├── security/       user loading for login, per-request permission check, auth rate limit
├── logging/        request id, access log, user id in log lines
├── exception/      custom exceptions and GlobalExceptionHandler
├── dto/            ApiResponse envelope, PageResponse for lists
└── feature/
    ├── auth/       login, register, refresh, logout, me; token issuing
    ├── user/       user CRUD
    ├── company/    company CRUD
    ├── role/       role CRUD with permissions
    ├── permission/ permission CRUD
    └── file/       image upload
```

Each feature package contains a `CONTEXT.md` with its business rules and non-obvious decisions.

## Testing

```bash
./mvnw test
```

- Service and security tests use Mockito and need no database.
- Controller tests use `@WebMvcTest` with the real security configuration and mocked services.
- Integration tests (`*IntegrationTest`, `SpringRestWithAiApplicationTests`) start the full context with the `test`
  profile against the MySQL database `hr_test` (never H2). Flyway builds its schema; tests remove the rows they create.
  Create the empty database once and grant the app user access to it:

  ```bash
  docker exec -it springboot-mysql mysql -uroot -p -e "
    CREATE DATABASE hr_test CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
    GRANT ALL PRIVILEGES ON hr_test.* TO 'springboot'@'%';"
  ```

  Export `TEST_DB_PASSWORD` with the app password (no default). `TEST_DB_URL` and `TEST_DB_USERNAME` point the tests at another server.

## Running in Production

`package` also runs the tests, so `hr_test` must be available (or add `-DskipTests` if they already ran).

```bash
./mvnw clean package

export SPRING_PROFILES_ACTIVE=prod
export DB_URL=<jdbc-url> DB_USERNAME=<user> DB_PASSWORD=<password>
export JWT_SECRET=<random string of at least 32 bytes>
export CORS_ALLOWED_ORIGINS=<frontend-origin>
export UPLOAD_BASE_DIR=<absolute-path>
java -jar target/spring-rest-with-ai-0.0.1-SNAPSHOT.jar
```

- Swagger UI and the OpenAPI document are disabled in the `prod` profile.
- Create the permissions and roles before opening the API to users (see the warning in [Configure](#2-configure)).

## Troubleshooting

| Symptom                                                            | Cause and fix                                                                                         |
|--------------------------------------------------------------------|-------------------------------------------------------------------------------------------------------|
| `Access denied for user 'springboot'@'localhost'`                  | Connected to another MySQL on 3306. Use the container on 3307 or set `DB_URL`.                        |
| Uploaded images land in an `uploads/` folder outside the project   | The app was started from a parent directory. Set the IDE working directory to this folder, or set `UPLOAD_BASE_DIR` to an absolute path. |
| Browser does not keep the `refresh_token` cookie                   | The cookie is `Secure`; over plain HTTP (other than `localhost`) set `JWT_COOKIE_SECURE=false`.        |
| `403` on an endpoint a user should reach                           | The user's roles lack the matching permission. Role changes apply after the user logs in or refreshes. |
| `401` on `POST /auth/logout`                                       | An expired `Authorization` header was sent; send only the refresh token (cookie or body).             |
| `409` "updated by someone else" on `PUT`                           | Another request changed the same record first (optimistic locking). Reload the record and retry. |
| Startup fails with `Schema-validation: ...`                         | An entity does not match the migrated schema. Add a migration for the entity change.                  |

## Documentation

| Document                                         | Content                                       |
|--------------------------------------------------|-----------------------------------------------|
| [docs/ARCHITECTURE.md](docs/ARCHITECTURE.md)     | Design, diagrams, request workflow, decisions |
| [docs/API_SPEC.md](docs/API_SPEC.md)             | Endpoint contracts                            |
| [docs/DATABASE.md](docs/DATABASE.md)             | Tables, columns, constraints                  |
| [docs/PROJECT-RULES.md](docs/PROJECT-RULES.md)   | Coding conventions                            |
| [docs/decisions/](docs/decisions/)               | Architecture decision records                 |
| [docs/PROJECT-STATUS.md](docs/PROJECT-STATUS.md) | Progress and open warnings                    |
