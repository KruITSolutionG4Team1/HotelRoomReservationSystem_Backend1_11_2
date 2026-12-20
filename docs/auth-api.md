# Auth API (v1)

Status: contract confirmed by project lead.

Base path: `/api/v1/auth`

## Token strategy (agreed default)
- Access token: JWT (Bearer), short-lived (`expiresIn` seconds, `expiresInMs` also returned).
- Refresh token: opaque random token, stored as SHA-256 hash in DB, rotated on refresh, revoked on logout/reset.
- Logout invalidates the refresh token. Access JWT remains valid until expiry (no blacklist). Clients must discard tokens on logout.

## Endpoints

### POST `/api/v1/auth/register` (public)
Request:
```json
{ "fullName": "string", "email": "user@example.com", "phone": "+85512345678", "password": "Password1!" }
```
Notes: `phone` accepts spaces/`()/-/.`; server normalizes to E.164 and validates (Cambodia `+855`/local `0...` default, or international `+...`). Password min 8 with upper/lower/number/special.
Behavior:
- Creates a new `CUSTOMER` account with `emailVerified=false` and sends a verification email.
- If the email already belongs to an **unverified CUSTOMER**, registration is treated as a re-registration: profile/phone/password are replaced, previous verification tokens are invalidated, and a new verification email is sent.
- If the email belongs to a verified account (or a non-customer account), registration is rejected.
Response `200`:
```json
{ "success": true, "message": "Success", "data": { "id": 1, "fullName": "...", "email": "...", "role": "CUSTOMER", "emailVerified": false, "message": "Registration successful. Please verify your email." } }
```
Errors: `400` validation, `409` duplicate verified/non-customer email, `429` rate limited.

### POST `/api/v1/auth/login` (public)
Request:
```json
{ "email": "user@example.com", "password": "Password1!" }
```
Response `200`:
```json
{
  "success": true,
  "message": "Success",
  "data": {
    "accessToken": "jwt...",
    "refreshToken": "opaque...",
    "tokenType": "Bearer",
    "expiresIn": 900,
    "expiresInMs": 900000,
    "user": { "id": 1, "fullName": "...", "email": "...", "phone": "+85512345678", "role": "CUSTOMER", "staffDuty": null, "emailVerified": true }
  }
}
```
Errors: `401` invalid credentials / inactive / email not verified.

### POST `/api/v1/auth/refresh` (public)
Request: `{ "refreshToken": "opaque..." }`
Response `200`: same token fields as login (`accessToken`,`refreshToken`,`tokenType`,`expiresIn`,`expiresInMs`).
Errors: `401` invalid/expired/revoked refresh token.

### POST `/api/v1/auth/logout` (public, idempotent)
Request: `{ "refreshToken": "opaque..." }` (optional body)
Response `200`: `{ "success": true, "message": "Logged out", "data": null }`

### POST `/api/v1/auth/verify-email` (public)
Request: `{ "token": "raw-token-from-email-link" }`
Response `200`: success message. Errors: `400` invalid/expired/used token. On success a welcome email is sent.

### POST `/api/v1/auth/request-otp` (public)
Request: `{ "email": "user@example.com" }`
Response `200`: generic success — `{ "message": "If the account exists, a verification code has been sent" }` (does not reveal account existence). Only active, unverified accounts receive an email. Rate limited.
Behavior: issues a 6-digit OTP (stored as SHA-256 hash, 10-minute expiry, max 5 attempts). Any previously active OTP for the user is invalidated.

### POST `/api/v1/auth/verify-otp` (public)
Request: `{ "email": "user@example.com", "code": "123456" }`
Response `200`: `{ "message": "Email verified" }`. On success the welcome email is sent and the OTP becomes single-use.
Errors: `400` invalid/expired/used OTP or wrong code (a wrong code counts toward the 5-attempt limit; the code is consumed once the limit is reached). Rate limited.

### POST `/api/v1/auth/resend-verification` (public)
Request: `{ "email": "user@example.com" }`
Response `200`: generic success (does not reveal account existence). Rate limited.

### POST `/api/v1/auth/forgot-password` (public)
Request: `{ "email": "user@example.com" }`
Response `200`: generic success (does not reveal account existence). Only verified active accounts receive a reset email. Rate limited.

### POST `/api/v1/auth/reset-password` (public)
Request: `{ "token": "raw-token-from-email-link", "newPassword": "NewPassword1!" }`
Response `200`: success message. Errors: `400` invalid/expired/used token. On success a password-reset confirmation email is sent.

### GET `/api/v1/auth/me` (authenticated)
Header: `Authorization: Bearer <accessToken>`
Response `200`: `AuthUserResponse` (`id, fullName, email, phone, role, staffDuty, emailVerified`).
Errors: `401` missing/invalid token.

## Admin staff/account creation (protected)
- `POST /api/v1/users/staff`
- Roles: `ADMIN`, `SUPER_ADMIN`
- Request:
```json
{ "fullName":"...", "email":"...", "phone":"+855...", "password":"Password1!", "role":"STAFF|ADMIN|SUPER_ADMIN", "staffDuty":"FRONT_DESK|HOUSEKEEPING|null" }
```
Rules: no `CUSTOMER` here; `STAFF` requires `staffDuty`; `ADMIN/SUPER_ADMIN` must not have `staffDuty`.

## Security/ops notes
- Public auth endpoints are rate-limited (HTTP 429).
- JWT secret must be >= 32 bytes (`openssl rand -base64 32`).
- Email delivery is required for register/resend/reset/OTP flows; failed delivery returns server error and the client should retry/resend.
- OTP codes are never logged or stored in plaintext; only the SHA-256 hash is persisted.
- Stale unverified CUSTOMER accounts and expired/used tokens (including OTP codes) are purged by scheduled cleanup (`app.auth.cleanup-*`).

## RBAC
- Public: register/login/refresh/logout/verify-email/request-otp/verify-otp/resend-verification/forgot-password/reset-password, health, swagger.
- Default: all other `/api/v1/**` require authentication.
- Authorities: `ROLE_CUSTOMER|ROLE_STAFF|ROLE_ADMIN|ROLE_SUPER_ADMIN`; staff also gets `DUTY_FRONT_DESK|DUTY_HOUSEKEEPING`.
- Business endpoint ownership/permission checks must be enforced in service/controller as endpoints are implemented.
