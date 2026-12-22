# Auth Feature Context

Implements `/api/v1/auth/{login,register,refresh,logout}` per `docs/API_SPEC.md` and ADR-001.

- `AuthController` owns everything HTTP: the `refresh_token` cookie (HttpOnly, SameSite=Lax, Path=/api/v1/auth,
  Secure from `jwt.cookie-secure`), picking the token (cookie first, then body), and `User-Agent` / IP.
- `AuthServiceImpl` holds the flow: login authenticates through `AuthenticationManager`; register delegates to
  `UserService.create` (email check + BCrypt) with the `USER` role and no company; logout revokes the given refresh
  token, or all of the user's tokens when only an access token is present.
- `TokenProvider` issues tokens. Access token: HS256 JWT, `jwt.access-token-expiration` seconds (900), `roles`
  claim filtered to `ROLE_*`. Refresh token: 32 random bytes, Base64URL; only the SHA-256 hex hash is stored.
- Refresh rotates: the presented token is revoked and a new pair is issued. Unknown, revoked or expired tokens
  raise `BadCredentialsException`, which `GlobalExceptionHandler` maps to 401.
- `refresh_tokens.user_id` has `ON DELETE CASCADE` (`@OnDelete`), so deleting a user removes their tokens.
- `TokenProvider` is a separate component so `AuthServiceImpl` stays under the constructor-size limit.
- `GET /api/v1/auth/me` reads the email from the access token subject and returns `UserResponse`.
- `SecurityConfig` enforces JWT on everything except the four public auth POSTs, `/uploads/**`, `/` and Swagger.
  Authorities come from the `roles` claim as is via the `jwtAuthenticationConverter` bean in `config/JwtConfig`
  (empty prefix, because `TokenProvider` already writes `ROLE_{name}`); `JwtConfigTest` locks this convention.
- Authorization: `security/PermissionAuthorizationManager` runs for every non-public request. It loads the
  permissions for the HTTP method, matches `api_path` patterns against the path, and grants access when one of
  the caller's `ROLE_*` authorities holds a matching permission. No matching permission: authentication is enough.
  Anonymous tokens are rejected explicitly because `AnonymousAuthenticationToken.isAuthenticated()` is true.
- Not done: revoked-token reuse detection, cleanup of expired rows, caching of permission lookups.
