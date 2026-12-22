# API Specification

> All endpoints return `ApiResponse<T>` wrapper.
> Update this file whenever endpoints change.

---

## Base URL

```
Development: http://localhost:8080/api/v1
Production:  https://api.example.com/api/v1
```

---

## Authentication

All endpoints require JWT in `Authorization: Bearer <accessToken>` header, except
`POST /auth/login`, `/auth/register`, `/auth/refresh`, `/auth/logout`, `GET /uploads/**` and Swagger.
A missing, invalid or expired access token returns 401 with `WWW-Authenticate: Bearer` and an `ApiResponse` body.
In Swagger UI, use **Authorize** and paste the access token.

**Authorization (403):** if the request's method and path match a row in `permissions` (`api_path` supports
`{id}` patterns), at least one of the caller's roles must hold that permission (`permission_role`); otherwise
403 with an `ApiResponse` body. Endpoints with no matching permission (e.g. `GET /auth/me`) only need a valid
access token. Role changes apply on the next login or refresh, because roles are read from the access token.

---

## 1. Auth

### POST /auth/login

Login and receive tokens.

**Request Body:**

```json
{
  "email": "admin@example.com",
  "password": "password123"
}
```

**Success Response (200):**

```json
{
  "statusCode": 200,
  "data": {
    "accessToken": "eyJ...",
    "refreshToken": "eyJ..."
  },
  "message": "Login successful",
  "timestamp": "20xx-02-28T10:00:00"
}
```

**Also sets cookie:**

```
Set-Cookie: refresh_token=eyJ...;
            HttpOnly; Secure; SameSite=Lax;
            Path=/api/v1/auth; Max-Age=259200
```

**Errors:**

| Status | When                      |
|--------|---------------------------|
| 400    | Missing email or password |
| 401    | Invalid credentials       |

**Notes:**

- Access token: JWT (HS256), 15 minutes, claims `sub` (email) and `roles` (`ROLE_{name}` only).
- Refresh token: opaque random string (not a JWT), 3 days. Only its SHA-256 hash is stored in `refresh_tokens`.
- The cookie `Secure` flag follows `jwt.cookie-secure` (env `JWT_COOKIE_SECURE`, default `true`).

---

### POST /auth/register

Register a new user account.

**Request Body:**

```json
{
  "name": "Nguyen Van A",
  "email": "user@example.com",
  "password": "password123",
  "age": 25,
  "gender": "MALE",
  "address": "Ho Chi Minh City"
}
```

**Success Response (201):**

```json
{
  "statusCode": 201,
  "data": {
    "id": 1,
    "name": "Nguyen Van A",
    "email": "user@example.com",
    "age": 25,
    "gender": "MALE",
    "address": "Ho Chi Minh City",
    "createdAt": "20xx-02-28T10:00:00Z"
  },
  "message": "User registered",
  "timestamp": "20xx-02-28T10:00:00"
}
```

**Errors:**

| Status | When                                                              |
|--------|-------------------------------------------------------------------|
| 400    | Validation failed (blank name, invalid email, password < 8 chars) |
| 409    | Email already exists                                              |

**Notes:** the new user gets the `USER` role (if it exists) and no company. The response uses the same shape as
`GET /users/{id}`, so it also contains `avatar`, `company` (null), `roles` and `updatedAt`.

---

### POST /auth/refresh

Get new access token using refresh token.

**Sources (backend checks in order):**

1. Cookie `refresh_token` (SPA — browser sends automatically)
2. Request body `refreshToken` (Mobile — sends explicitly)

**Request Body (mobile only):**

```json
{
  "refreshToken": "eyJ..."
}
```

**Success Response (200):**

```json
{
  "statusCode": 200,
  "data": {
    "accessToken": "eyJ...(new)",
    "refreshToken": "eyJ...(new)"
  },
  "message": "Token refreshed",
  "timestamp": "20xx-02-28T10:15:00"
}
```

Also sets new `refresh_token` cookie (replaces old one). The old refresh token is revoked (rotation),
so reusing it returns 401.

**Errors:**

| Status | When                             |
|--------|----------------------------------|
| 401    | No refresh token provided        |
| 401    | Refresh token expired or revoked |

---

### POST /auth/logout

Invalidate refresh token and clear cookie.

**Request:** No body needed. The backend revokes, in order of preference:

1. the refresh token from the `refresh_token` cookie,
2. the refresh token from an optional body `{ "refreshToken": "..." }` (mobile),
3. otherwise, all refresh tokens of the user identified by `Authorization: Bearer <accessToken>`.

Always returns 200 and clears the cookie, even if no token was found. An access token stays valid until it
expires (max 15 minutes).

**Success Response (200):**

```json
{
  "statusCode": 200,
  "data": null,
  "message": "Logged out",
  "timestamp": "20xx-02-28T11:00:00"
}
```

**Also clears cookie:**

```
Set-Cookie: refresh_token=; Max-Age=0; Path=/api/v1/auth
```

---

### GET /auth/me

Get current logged-in user info.

**Success Response (200):**

```json
{
  "statusCode": 200,
  "data": {
    "id": 1,
    "name": "Nguyen Van A",
    "email": "user@example.com",
    "age": 25,
    "gender": "MALE",
    "address": "Ho Chi Minh City",
    "avatar": null,
    "company": {
      "id": 1,
      "name": "HoiDanIT"
    },
    "roles": [
      {
        "id": 1,
        "name": "ADMIN"
      }
    ]
  },
  "message": "Success",
  "timestamp": "20xx-02-28T10:00:00"
}
```

---

## 2. Users

### GET /users 🔒

List all users with pagination.

**Query Parameters** (same for every list endpoint: users, companies, roles, permissions):

| Param | Type   | Default | Description                                                 |
|-------|--------|---------|-------------------------------------------------------------|
| page  | int    | 1       | Page number (1-based, min 1)                                |
| size  | int    | 10      | Items per page (1..100)                                     |
| sort  | string | id,asc  | `field,asc` or `field,desc`; field must be sortable (below) |

Sortable fields: users `id, name, email, age, createdAt, updatedAt`; companies `id, name, address, createdAt,
updatedAt`; roles `id, name, createdAt, updatedAt`; permissions `id, name, apiPath, method, module, createdAt,
updatedAt`. Ties are broken by `id`. A page past the end returns an empty `result`.

**Success Response (200):**

```json
{
  "statusCode": 200,
  "data": {
    "meta": {
      "page": 1,
      "pageSize": 10,
      "pages": 5,
      "total": 50
    },
    "result": [
      {
        "id": 1,
        "name": "Nguyen Van A",
        "email": "user@example.com",
        "age": 25,
        "gender": "MALE",
        "address": "Ho Chi Minh City",
        "avatar": null,
        "company": {
          "id": 1,
          "name": "HoiDanIT"
        },
        "roles": [
          {
            "id": 1,
            "name": "ADMIN"
          }
        ],
        "createdAt": "20xx-02-28T10:00:00Z",
        "updatedAt": null
      }
    ]
  },
  "message": "Fetch all users",
  "timestamp": "20xx-02-28T10:00:00"
}
```

**Errors:**

| Status | When                                                             |
|--------|------------------------------------------------------------------|
| 400    | `page` < 1, `size` outside 1..100, unknown sort field or direction |

---

### GET /users/{id} 🔒

Get a single user by ID.

**Success Response (200):**

```json
{
  "statusCode": 200,
  "data": {
    "id": 1,
    "name": "Nguyen Van A",
    "email": "user@example.com",
    "age": 25,
    "gender": "MALE",
    "address": "Ho Chi Minh City",
    "avatar": null,
    "company": {
      "id": 1,
      "name": "HoiDanIT"
    },
    "roles": [
      {
        "id": 1,
        "name": "ADMIN"
      }
    ],
    "createdAt": "20xx-02-28T10:00:00Z",
    "updatedAt": null
  },
  "message": "Fetch user",
  "timestamp": "20xx-02-28T10:00:00"
}
```

**Errors:**

| Status | When           |
|--------|----------------|
| 404    | User not found |

---

### POST /users 🔒

Create a new user (admin operation — assigns company and roles).

**Request Body:**

```json
{
  "name": "Tran Thi B",
  "email": "tran@example.com",
  "password": "password123",
  "age": 30,
  "gender": "FEMALE",
  "address": "Ha Noi",
  "avatar": "1700000000000_avatar.png",
  "companyId": 1,
  "roleIds": [
    3,
    5
  ]
}
```

**Success Response (201):**

```json
{
  "statusCode": 201,
  "data": {
    "id": 2,
    "name": "Tran Thi B",
    "email": "tran@example.com",
    "age": 30,
    "gender": "FEMALE",
    "address": "Ha Noi",
    "avatar": "1700000000000_avatar.png",
    "company": {
      "id": 1,
      "name": "HoiDanIT"
    },
    "roles": [
      {
        "id": 3,
        "name": "HR"
      },
      {
        "id": 5,
        "name": "USER"
      }
    ],
    "createdAt": "20xx-02-28T10:00:00Z"
  },
  "message": "User created",
  "timestamp": "20xx-02-28T10:00:00"
}
```

**Errors:**

| Status | When                      |
|--------|---------------------------|
| 400    | Validation failed         |
| 404    | Company or Role not found |
| 409    | Email already exists      |

**Validation:** `password` 8..100 characters (same as registration). `avatar` is optional and must be a stored
upload file name (`fileName` from `POST /files`, pattern `[A-Za-z0-9._-]{1,255}`), not a path or URL.

---

### PUT /users 🔒

Update an existing user. PUT replaces the whole record: send every field you want to keep.

**Request Body (full):**

```json
{
  "id": 2,
  "name": "Tran Thi B Updated",
  "email": "tran@example.com",
  "password": "newPassword123",
  "age": 31,
  "gender": "FEMALE",
  "address": "Da Nang",
  "avatar": "1700000000000_avatar.png",
  "companyId": 2,
  "roleIds": [
    3
  ]
}
```

**Success Response (200):**

```json
{
  "statusCode": 200,
  "data": {
    "id": 2,
    "name": "Tran Thi B Updated",
    "email": "tran@example.com",
    "age": 31,
    "gender": "FEMALE",
    "address": "Da Nang",
    "avatar": "1700000000000_avatar.png",
    "company": {
      "id": 2,
      "name": "FPT Software"
    },
    "roles": [
      {
        "id": 3,
        "name": "HR"
      }
    ],
    "updatedAt": "20xx-02-28T11:00:00Z"
  },
  "message": "User updated",
  "timestamp": "20xx-02-28T11:00:00"
}
```

**Errors:**

| Status | When                             |
|--------|----------------------------------|
| 400    | Validation failed                |
| 404    | User, Company, or Role not found |
| 409    | Email already exists             |

**Note:** PUT replaces the whole record. Omitted optional fields (`age`, `gender`, `address`, `avatar`,
`companyId`) become null — e.g. leaving out `avatar` removes the avatar, a null `companyId` removes the company.
`email` and `password` are the exceptions: omitted (null) keeps the current value, and a blank `password` also
keeps the current hash. A new `email` must not belong to another user (409). A new `password` must be 8..100
characters and is BCrypt-hashed. `avatar` follows the same rule as POST. `roleIds` is required and replaces all
roles.

---

### DELETE /users/{id} 🔒

Delete a user. Also revokes all their refresh tokens.

**Success Response (200):**

```json
{
  "statusCode": 200,
  "data": null,
  "message": "User deleted",
  "timestamp": "20xx-02-28T12:00:00"
}
```

**Errors:**

| Status | When           |
|--------|----------------|
| 404    | User not found |

---

## 3. Companies

### GET /companies 🔒

List all companies with pagination (`page`, `size`, `sort` — see `GET /users`).

**Success Response (200):**

```json
{
  "statusCode": 200,
  "data": {
    "meta": { "page": 1, "pageSize": 10, "pages": 1, "total": 1 },
    "result": [
      {
        "id": 1,
        "name": "HoiDanIT",
        "description": "Education platform",
        "address": "Ho Chi Minh City",
        "logo": "/logos/hoidanit.png",
        "createdAt": "20xx-01-01T00:00:00Z",
        "updatedAt": null
      }
    ]
  },
  "message": "Fetch all companies",
  "timestamp": "20xx-02-28T10:00:00"
}
```

---

### GET /companies/{id} 🔒

**Success Response (200):**

```json
{
  "statusCode": 200,
  "data": {
    "id": 1,
    "name": "HoiDanIT",
    "description": "Education platform",
    "address": "Ho Chi Minh City",
    "logo": "/logos/hoidanit.png",
    "createdAt": "20xx-01-01T00:00:00Z",
    "updatedAt": null
  },
  "message": "Fetch company",
  "timestamp": "20xx-02-28T10:00:00"
}
```

**Errors:**

| Status | When              |
|--------|-------------------|
| 404    | Company not found |

---

### POST /companies 🔒

**Request Body:**

```json
{
  "name": "FPT Software",
  "description": "IT outsourcing",
  "address": "Ha Noi",
  "logo": "/logos/fpt.png"
}
```

**Success Response (201):**

```json
{
  "statusCode": 201,
  "data": {
    "id": 2,
    "name": "FPT Software",
    "description": "IT outsourcing",
    "address": "Ha Noi",
    "logo": "/logos/fpt.png",
    "createdAt": "20xx-02-28T10:00:00Z"
  },
  "message": "Company created",
  "timestamp": "20xx-02-28T10:00:00"
}
```

**Errors:**

| Status | When                           |
|--------|--------------------------------|
| 400    | Validation failed (blank name) |

---

### PUT /companies 🔒

**Request Body:**

```json
{
  "id": 2,
  "name": "FPT Software Updated",
  "description": "Technology services",
  "address": "Da Nang",
  "logo": "/logos/fpt-new.png"
}
```

**Success Response (200):** same structure as POST.

**Errors:**

| Status | When              |
|--------|-------------------|
| 400    | Validation failed |
| 404    | Company not found |

---

### DELETE /companies/{id} 🔒

**Success Response (200):**

```json
{
  "statusCode": 200,
  "data": null,
  "message": "Company deleted",
  "timestamp": "20xx-02-28T12:00:00"
}
```

**Errors:**

| Status | When              |
|--------|-------------------|
| 404    | Company not found |

**Note:** Deleting a company sets `company_id = null` on all associated users (does NOT delete users).

---

## 4. Roles

### GET /roles 🔒

List all roles with pagination (`page`, `size`, `sort` — see `GET /users`).

**Success Response (200):**

```json
{
  "statusCode": 200,
  "data": {
    "meta": { "page": 1, "pageSize": 10, "pages": 1, "total": 5 },
    "result": [
      {
        "id": 1,
        "name": "ADMIN",
        "description": "Full system access",
        "permissions": [
          { "id": 1, "name": "CREATE_USER", "apiPath": "/api/v1/users", "method": "POST", "module": "USER" },
          { "id": 4, "name": "VIEW_USERS", "apiPath": "/api/v1/users", "method": "GET", "module": "USER" }
        ],
        "createdAt": "20xx-01-01T00:00:00Z",
        "updatedAt": null
      }
    ]
  },
  "message": "Fetch all roles",
  "timestamp": "20xx-02-28T10:00:00"
}
```

---

### GET /roles/{id} 🔒

**Success Response (200):** single role with permissions array (same structure as list item above).

**Errors:**

| Status | When           |
|--------|----------------|
| 404    | Role not found |

---

### POST /roles 🔒

**Request Body:**

```json
{
  "name": "HR",
  "description": "Human resources management",
  "permissionIds": [1, 2, 4, 8]
}
```

**Success Response (201):**

```json
{
  "statusCode": 201,
  "data": {
    "id": 3,
    "name": "HR",
    "description": "Human resources management",
    "permissions": [
      {
        "id": 1,
        "name": "CREATE_USER",
        "apiPath": "/api/v1/users",
        "method": "POST",
        "module": "USER"
      },
      {
        "id": 2,
        "name": "UPDATE_USER",
        "apiPath": "/api/v1/users",
        "method": "PUT",
        "module": "USER"
      },
      {
        "id": 4,
        "name": "VIEW_USERS",
        "apiPath": "/api/v1/users",
        "method": "GET",
        "module": "USER"
      },
      {
        "id": 8,
        "name": "VIEW_COMPANIES",
        "apiPath": "/api/v1/companies",
        "method": "GET",
        "module": "COMPANY"
      }
    ],
    "createdAt": "20xx-02-28T10:00:00Z"
  },
  "message": "Role created",
  "timestamp": "20xx-02-28T10:00:00"
}
```

**Errors:**

| Status | When                                 |
|--------|--------------------------------------|
| 400    | Validation failed (blank name)       |
| 404    | One or more Permission IDs not found |
| 409    | Role name already exists             |

**Note:** role names are unique, because authorization matches roles by name.

---

### PUT /roles 🔒

**Request Body:**

```json
{
  "id": 3,
  "name": "HR",
  "description": "Updated description",
  "permissionIds": [1, 2, 4, 5, 8]
}
```

**Success Response (200):** same structure as POST.

**Note:** `permissionIds` replaces the entire permission list (not additive).

**Errors:**

| Status | When                         |
|--------|------------------------------|
| 400    | Validation failed                 |
| 404    | Role or Permission not found      |
| 409    | Name already used by another role |

---

### DELETE /roles/{id} 🔒

**Success Response (200):**

```json
{
  "statusCode": 200,
  "data": null,
  "message": "Role deleted",
  "timestamp": "20xx-02-28T12:00:00"
}
```

**Note:** Also removes this role from all users who had it (clears join table entries).

**Errors:**

| Status | When           |
|--------|----------------|
| 404    | Role not found |

---

## 5. Permissions

### GET /permissions 🔒

List all permissions with pagination (`page`, `size`, `sort` — see `GET /users`).

**Success Response (200):**

```json
{
  "statusCode": 200,
  "data": {
    "meta": { "page": 1, "pageSize": 10, "pages": 1, "total": 10 },
    "result": [
      {
        "id": 1,
        "name": "CREATE_USER",
        "apiPath": "/api/v1/users",
        "method": "POST",
        "module": "USER",
        "createdAt": "20xx-01-01T00:00:00Z",
        "updatedAt": null
      }
    ]
  },
  "message": "Fetch all permissions",
  "timestamp": "20xx-02-28T10:00:00"
}
```

---

### GET /permissions/{id} 🔒

**Success Response (200):** single permission (same structure as list item above).

**Errors:**

| Status | When                 |
|--------|----------------------|
| 404    | Permission not found |

---

### POST /permissions 🔒

**Request Body:**

```json
{
  "name": "CREATE_USER",
  "apiPath": "/api/v1/users",
  "method": "POST",
  "module": "USER"
}
```

**Success Response (201):**

```json
{
  "statusCode": 201,
  "data": {
    "id": 1,
    "name": "CREATE_USER",
    "apiPath": "/api/v1/users",
    "method": "POST",
    "module": "USER",
    "createdAt": "20xx-02-28T10:00:00Z"
  },
  "message": "Permission created",
  "timestamp": "20xx-02-28T10:00:00"
}
```

**Errors:**

| Status | When                                           |
|--------|------------------------------------------------|
| 400    | Validation failed (blank name, invalid method) |
| 409    | Duplicate apiPath + method combination         |

---

### PUT /permissions 🔒

**Request Body:**

```json
{
  "id": 1,
  "name": "CREATE_USER",
  "apiPath": "/api/v1/users",
  "method": "POST",
  "module": "USER"
}
```

**Success Response (200):** same structure as POST.

**Errors:**

| Status | When                                                      |
|--------|-----------------------------------------------------------|
| 400    | Validation failed                                         |
| 404    | Permission not found                                      |
| 409    | Duplicate apiPath + method (if changed to existing combo) |

---

### DELETE /permissions/{id} 🔒

**Success Response (200):**

```json
{
  "statusCode": 200,
  "data": null,
  "message": "Permission deleted",
  "timestamp": "20xx-02-28T12:00:00"
}
```

**Note:** Also removes this permission from all roles (clears join table entries).

**Errors:**

| Status | When                 |
|--------|----------------------|
| 404    | Permission not found |

---

## Error Response Format

All errors follow this structure:

```json
{
  "statusCode": 400,
  "data": null,
  "message": "Detailed error message",
  "timestamp": "20xx-02-28T10:00:00"
}
```

Validation errors include field details:

```json
{
  "statusCode": 400,
  "data": {
    "email": "Invalid email format",
    "password": "Password must be 8-100 characters",
    "name": "Name is required"
  },
  "message": "Validation failed",
  "timestamp": "20xx-02-28T10:00:00"
}
```

---

## 6. Files

### POST /files 🔒

Upload a single file to the server. The returned `fileName` is then used to update
`avatar` (user) or `logo` (company) via their respective PUT endpoints.

**Request:** `multipart/form-data`

| Field  | Type   | Required | Description                             |
|--------|--------|----------|-----------------------------------------|
| file   | file   | yes      | The file to upload                      |
| folder | string | yes      | Target sub-folder: `avatars` or `logos` |

**Validation rules (rejected with 400 if violated):**

| Rule               | Constraint                                                  |
|--------------------|-------------------------------------------------------------|
| File name          | Must not be blank. Characters other than `A-Z a-z 0-9 . _ -` are replaced with `_`; any client path is dropped; max 100 chars |
| Allowed extensions | `jpg`, `jpeg`, `png`, `gif`, `webp`                         |
| Max file size      | 5 MB (5,242,880 bytes)                                      |
| Allowed folders    | `avatars`, `logos`                                          |

**Success Response (201):**

```json
{
  "statusCode": 201,
  "data": {
    "fileName": "1709123456789_avatar.jpg",
    "folder": "avatars",
    "fileUrl": "/uploads/avatars/1709123456789_avatar.jpg",
    "size": 204800,
    "uploadedAt": "20xx-02-28T10:00:00Z"
  },
  "message": "File uploaded",
  "timestamp": "20xx-02-28T10:00:00"
}
```

**Errors:**

| Status | When                                                    |
|--------|---------------------------------------------------------|
| 400    | No file provided                                        |
| 400    | File name is blank or has no name/extension part        |
| 400    | File extension not allowed (only jpg/jpeg/png/gif/webp) |
| 400    | File size exceeds 5 MB                                  |
| 400    | Folder value is not `avatars` or `logos`                |
| 413    | Request exceeds the servlet limit (file > 6 MB)         |

**Usage flow:**

```
1. POST /api/v1/files  →  { fileName: "1709123456789_avatar.jpg", ... }
2a. PUT /api/v1/users  →  { id: 1, ..., avatar: "1709123456789_avatar.jpg" }
2b. PUT /api/v1/companies  →  { id: 1, ..., logo: "1709123456789_logo.png" }
```

**File storage:**

- Files are saved under `{upload-dir}/{folder}/` on the server file system
- `upload-dir` is configured via `app.upload.base-dir` in `application.yml`
- Stored file name = `{epochMillis}_{sanitizedOriginalName}` to avoid collisions
- Served as static resources at `/uploads/**` (public, no JWT)

---

## Endpoint Summary

| Method | Endpoint          | Auth | Description                 |
|--------|-------------------|------|-----------------------------|
| POST   | /auth/login       | 🔓   | Login                       |
| POST   | /auth/register    | 🔓   | Register                    |
| POST   | /auth/refresh     | 🔓   | Refresh token               |
| POST   | /auth/logout      | 🔒   | Logout                      |
| GET    | /auth/me          | 🔒   | Current user info           |
| GET    | /users            | 🔒   | List users                  |
| GET    | /users/{id}       | 🔒   | Get user                    |
| POST   | /users            | 🔒   | Create user                 |
| PUT    | /users            | 🔒   | Update user                 |
| DELETE | /users/{id}       | 🔒   | Delete user                 |
| GET    | /companies        | 🔒   | List companies              |
| GET    | /companies/{id}   | 🔒   | Get company                 |
| POST   | /companies        | 🔒   | Create company              |
| PUT    | /companies        | 🔒   | Update company              |
| DELETE | /companies/{id}   | 🔒   | Delete company              |
| GET    | /roles            | 🔒   | List roles                  |
| GET    | /roles/{id}       | 🔒   | Get role                    |
| POST   | /roles            | 🔒   | Create role                 |
| PUT    | /roles            | 🔒   | Update role                 |
| DELETE | /roles/{id}       | 🔒   | Delete role                 |
| GET    | /permissions      | 🔒   | List permissions            |
| GET    | /permissions/{id} | 🔒   | Get permission              |
| POST   | /permissions      | 🔒   | Create permission           |
| PUT    | /permissions      | 🔒   | Update permission           |
| DELETE | /permissions/{id} | 🔒   | Delete permission           |
| POST   | /files            | 🔒   | Upload file (avatar / logo) |
