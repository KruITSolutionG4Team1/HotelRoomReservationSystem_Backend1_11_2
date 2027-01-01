# StayZen Backend — Full API Reference (v1)

Complete API documentation for frontend clients, generated from the OpenAPI document
(`docs/openapi.json`) plus the security annotations in the source code.

- **Base URL (local dev)**: `http://localhost:8080`
- **API prefix**: `/api/v1`
- **Interactive docs**: `/swagger-ui.html` · **OpenAPI JSON**: `/v3/api-docs`
  (both disabled when running with the `prod` profile)
- **CORS**: allowed origins come from `APP_CORS_ALLOWED_ORIGINS` (default `http://localhost:3000`)

## Request conventions

- All request and response bodies are `application/json` (except file uploads, marked per endpoint).
- Authenticated requests must send `Authorization: Bearer <accessToken>`.

## Response envelope

Every response is wrapped in the same envelope:

```json
{ "success": true, "message": "Success", "data": { }, "timestamp": "2026-12-26T12:00:00Z" }
```

Errors use the same envelope with `success: false`, an error `message`, an optional field-level
`errors` map, and the failing `path`:

```json
{
  "success": false, "message": "Validation failed",
  "errors": { "email": "must be a well-formed email address" },
  "timestamp": "2026-12-26T12:00:00Z", "path": "/api/v1/auth/register"
}
```

### Status codes

| Code | Meaning |
| --- | --- |
| `200` / `201` | Success (`data` present) |
| `400` | Validation or bad input — see `errors` map |
| `401` | Missing, malformed, expired or forged JWT (or bad credentials) |
| `403` | Authenticated but role/duty not allowed (or resource ownership violated) |
| `404` | Resource not found (also returned instead of `403` for resources the caller may not know about) |
| `409` | Conflict (duplicate email, last-admin guard, state conflict) |
| `429` | Rate limited (auth endpoints) |
| `500` / `503` | Server error / dependency unavailable |

## Pagination

List endpoints accept Spring page parameters:

| Query param | Type | Default | Notes |
| --- | --- | --- | --- |
| `page` | int | `0` | zero-based page index |
| `size` | int | (endpoint-specific) | page size |
| `sort` | string | (endpoint-specific) | e.g. `createdAt,desc` |

Paginated responses use this shape (wrapped in the envelope as `data`):

```json
{
  "items": [], "page": 0, "size": 20,
  "totalItems": 0, "totalPages": 0, "hasNext": false, "hasPrevious": false
}
```

Date/time filters on reports and lists use ISO-8601 (`YYYY-MM-DD` or full `date-time`).

## Roles and access levels

| Level shown in this doc | Meaning |
| --- | --- |
| `Public` | No token required |
| `Any authenticated user` | Any valid JWT, any role |
| `CUSTOMER` / `STAFF` / `ADMIN` / `SUPER_ADMIN` | Requires that role (combinations are listed together) |
| `STAFF (FRONT_DESK)` etc. | Staff role restricted to a duty |
| `CUSTOMER, ADMIN, ...` | Any of the listed roles |

Roles: `CUSTOMER`, `STAFF`, `ADMIN`, `SUPER_ADMIN`. Staff additionally carry a duty
(`FRONT_DESK` or `HOUSEKEEPING`) surfaced as `staffDuty` on the user object; JWTs carry
`ROLE_*` and `DUTY_*` authorities.

Ownership rules (customer-owned resources under `/api/v1/me/**`, review authorship, etc.)
are enforced in addition to roles — accessing another user's resource returns `403`/`404`.

## Authentication

Base path: `/api/v1/auth`

Token strategy:

- **Access token**: JWT, sent as `Authorization: Bearer <accessToken>`, short-lived (default 15 minutes; `expiresIn` seconds and `expiresInMs` are returned).
- **Refresh token**: opaque random token, stored hashed (SHA-256) server-side, rotated on every refresh, revoked on logout/password reset.
- Logout invalidates the refresh token; the access JWT stays valid until it expires (no server-side blacklist) — clients must discard both tokens on logout.
- Public auth endpoints are rate-limited (HTTP `429`).

### POST `/api/v1/auth/register` (Public)
Request:
```json
{ "fullName": "string", "email": "user@example.com", "phone": "+85512345678", "password": "Password1!" }
```
Notes: `phone` accepts spaces/`()/-/.`; server normalizes to E.164 (Cambodia `+855`/local `0...` or international `+...`). Password min 8 chars with upper/lower/number/special.
Behavior: creates a `CUSTOMER` account with `emailVerified=false` and sends a verification email. Re-registering an **unverified CUSTOMER** email replaces profile/phone/password and re-sends the email; a verified or non-customer email is rejected (`409`).
Response `200`:
```json
{ "success": true, "message": "Success", "data": { "id": 1, "fullName": "...", "email": "...", "role": "CUSTOMER", "emailVerified": false, "message": "Registration successful. Please verify your email." } }
```
Errors: `400` validation, `409` duplicate, `429` rate limited.

### POST `/api/v1/auth/login` (Public)
Request: `{ "email": "user@example.com", "password": "Password1!" }`
Response `200`:
```json
{
  "success": true, "message": "Success",
  "data": {
    "accessToken": "jwt...", "refreshToken": "opaque...", "tokenType": "Bearer",
    "expiresIn": 900, "expiresInMs": 900000,
    "user": { "id": 1, "fullName": "...", "email": "...", "phone": "+85512345678", "role": "CUSTOMER", "staffDuty": null, "emailVerified": true }
  }
}
```
Errors: `401` invalid credentials / inactive account / email not verified.

### POST `/api/v1/auth/refresh` (Public)
Request: `{ "refreshToken": "opaque..." }`
Response `200`: same token fields as login. Errors: `401` invalid/expired/revoked refresh token.

### POST `/api/v1/auth/logout` (Public, idempotent)
Request: `{ "refreshToken": "opaque..." }` (optional). Response `200`: `{ "success": true, "message": "Logged out", "data": null }`

### POST `/api/v1/auth/verify-email` (Public)
Request: `{ "token": "raw-token-from-email-link" }` → `200` success (welcome email sent). Errors: `400` invalid/expired/used token.

### POST `/api/v1/auth/request-otp` (Public)
Request: `{ "email": "user@example.com" }` → `200` generic success (never reveals whether the account exists). Issues a 6-digit OTP: SHA-256 hashed, 10-minute expiry, max 5 attempts, previous OTPs invalidated. Rate limited.

### POST `/api/v1/auth/verify-otp` (Public)
Request: `{ "email": "user@example.com", "code": "123456" }` → `200` email verified (welcome email sent; OTP becomes single-use). Errors: `400` invalid/expired/used/wrong code (a wrong code counts toward the 5-attempt limit). Rate limited.

### POST `/api/v1/auth/resend-verification` (Public)
Request: `{ "email": "user@example.com" }` → `200` generic success. Rate limited.

### POST `/api/v1/auth/forgot-password` (Public)
Request: `{ "email": "user@example.com" }` → `200` generic success (only verified active accounts receive the email). Rate limited.

### POST `/api/v1/auth/reset-password` (Public)
Request: `{ "token": "raw-token-from-email-link", "newPassword": "NewPassword1!" }` → `200` success (confirmation email sent). Errors: `400` invalid/expired/used token.

### GET `/api/v1/auth/me` (Any authenticated user)
Header: `Authorization: Bearer <accessToken>` → `200` with `AuthUserResponse` (`id, fullName, email, phone, role, staffDuty, emailVerified`). Errors: `401` missing/invalid/expired token.

Security notes:

- JWT secret must be ≥ 32 bytes (`openssl rand -base64 64`).
- Email delivery must be configured for register/verify/reset/OTP flows; failed delivery returns `500` and the client should retry/resend.
- OTP codes and reset/verification tokens are never stored in plaintext (SHA-256 hash only) and are purged by scheduled cleanup.

## Endpoint index

| Section | Endpoints | Link |
| --- | --- | --- |
| Availability | 2 | [Availability](#availability) |
| Hotel | 12 | [Hotel](#hotel) |
| Room Types | 10 | [Room Types](#room-types) |
| Rooms | 8 | [Rooms](#rooms) |
| Room Inventory | 2 | [Room Inventory](#room-inventory) |
| Facilities | 5 | [Facilities](#facilities) |
| Reservations (Admin) | 16 | [Reservations (Admin)](#reservations-admin) |
| Customer Reservations | 5 | [Customer Reservations](#customer-reservations) |
| Payments | 12 | [Payments](#payments) |
| Receipts | 2 | [Receipts](#receipts) |
| Refunds | 6 | [Refunds](#refunds) |
| Front Desk | 1 | [Front Desk](#front-desk) |
| Housekeeping | 8 | [Housekeeping](#housekeeping) |
| Staff Service Requests | 7 | [Staff Service Requests](#staff-service-requests) |
| Customer Service Requests | 3 | [Customer Service Requests](#customer-service-requests) |
| Reviews | 3 | [Reviews](#reviews) |
| Staff Review Moderation | 3 | [Staff Review Moderation](#staff-review-moderation) |
| Customer Profile | 4 | [Customer Profile](#customer-profile) |
| Customer Account | 1 | [Customer Account](#customer-account) |
| Notifications | 8 | [Notifications](#notifications) |
| Admin Dashboard | 4 | [Admin Dashboard](#admin-dashboard) |
| Reports | 7 | [Reports](#reports) |
| Audit Logs | 2 | [Audit Logs](#audit-logs) |
| System Settings | 2 | [System Settings](#system-settings) |
| Staff Management | 11 | [Staff Management](#staff-management) |

## Availability

2 endpoint(s).

#### `GET /api/v1/availability/room-types/{roomTypeId}` — **Public**

| Param | In | Type | Required | Notes |
| --- | --- | --- | --- | --- |
| roomTypeId | path | int | yes |  |
| checkInDate | query | date | yes |  |
| checkOutDate | query | date | yes |  |

**Response `200`**: `data` is [`AvailabilityInfoResponse`](#availabilityinforesponse)


#### `GET /api/v1/availability/search` — **Public**

| Param | In | Type | Required | Notes |
| --- | --- | --- | --- | --- |
| checkInDate | query | date | yes |  |
| checkOutDate | query | date | yes |  |
| adults | query | int | yes |  |
| children | query | int | no |  |
| roomQuantity | query | int | yes |  |
| roomTypeId | query | int | no |  |
| category | query | enum | no | one of: `STANDARD`, `DELUXE`, `SUITE`, `FAMILY` |
| facilityIds | query | array[int] | no |  |

**Response `200`**: `data` is [`AvailabilitySearchResponse`](#availabilitysearchresponse)


## Hotel

12 endpoint(s).

#### `PUT /api/v1/hotel/admin/facilities` — **ADMIN, SUPER_ADMIN**

**Request body — `UpdateHotelFacilitiesRequest`**

| Field | Type | Required | Notes |
| --- | --- | --- | --- |
| facilityIds | array[int] | yes |  |

**Response `200`**: `data` is [`HotelResponse`](#hotelresponse)


#### `POST /api/v1/hotel/admin/images` — **ADMIN, SUPER_ADMIN**

**Request body — `HotelImageRequest`**

| Field | Type | Required | Notes |
| --- | --- | --- | --- |
| imageUrl | string | yes |  |
| caption | string | no |  |
| displayOrder | int | no |  |
| primary | boolean | no |  |

**Response `200`**: `data` is [`HotelImageResponse`](#hotelimageresponse)


#### `POST /api/v1/hotel/admin/images/upload` — **ADMIN, SUPER_ADMIN**

| Param | In | Type | Required | Notes |
| --- | --- | --- | --- | --- |
| caption | query | string | no |  |
| displayOrder | query | int | no |  |
| primary | query | boolean | no |  |

**Request body (`multipart/form-data`)**

| Field | Type | Required | Notes |
| --- | --- | --- | --- |
| file | string | yes | format: binary |

**Response `200`**: `data` is [`HotelImageResponse`](#hotelimageresponse)


#### `DELETE /api/v1/hotel/admin/images/{imageId}` — **ADMIN, SUPER_ADMIN**

| Param | In | Type | Required | Notes |
| --- | --- | --- | --- | --- |
| imageId | path | int | yes |  |

**Response `200`**: `data` is null


#### `PUT /api/v1/hotel/admin/images/{imageId}` — **ADMIN, SUPER_ADMIN**

| Param | In | Type | Required | Notes |
| --- | --- | --- | --- | --- |
| imageId | path | int | yes |  |

**Request body — `HotelImageRequest`**

| Field | Type | Required | Notes |
| --- | --- | --- | --- |
| imageUrl | string | yes |  |
| caption | string | no |  |
| displayOrder | int | no |  |
| primary | boolean | no |  |

**Response `200`**: `data` is [`HotelImageResponse`](#hotelimageresponse)


#### `GET /api/v1/hotel/admin/profile` — **ADMIN, SUPER_ADMIN**

**Response `200`**: `data` is [`HotelResponse`](#hotelresponse)


#### `PUT /api/v1/hotel/admin/profile` — **ADMIN, SUPER_ADMIN**

**Request body — `UpdateHotelRequest`**

| Field | Type | Required | Notes |
| --- | --- | --- | --- |
| hotelName | string | yes |  |
| description | string | no |  |
| address | string | no |  |
| city | string | no |  |
| country | string | no |  |
| phone | string | no |  |
| email | string | no |  |
| website | string | no |  |
| checkInTime | string | no |  |
| checkOutTime | string | no |  |
| taxRate | number | no |  |
| cancellationPolicy | string | no |  |
| paymentPolicy | string | no |  |
| otherPolicies | string | no |  |
| logoUrl | string | no |  |

**Response `200`**: `data` is [`HotelResponse`](#hotelresponse)


#### `POST /api/v1/hotel/admin/profile/logo` — **ADMIN, SUPER_ADMIN**

**Request body (`multipart/form-data`)**

| Field | Type | Required | Notes |
| --- | --- | --- | --- |
| file | string | yes | format: binary |

**Response `200`**: `data` is [`HotelResponse`](#hotelresponse)


#### `GET /api/v1/hotel/public` — **Public**

**Response `200`**: `data` is [`PublicHotelResponse`](#publichotelresponse)


#### `GET /api/v1/hotel/public/facilities` — **Public**

**Response `200`**: `data` is array of `FacilityResponse`


#### `GET /api/v1/hotel/public/images` — **Public**

**Response `200`**: `data` is array of `HotelImageResponse`


#### `GET /api/v1/hotel/public/policies` — **Public**

**Response `200`**: `data` is [`PublicHotelResponse`](#publichotelresponse)


## Room Types

10 endpoint(s).

#### `GET /api/v1/room-types` — **Any authenticated user**

| Param | In | Type | Required | Notes |
| --- | --- | --- | --- | --- |
| page | query | int | no |  |
| size | query | int | no |  |
| sortBy | query | string | no |  |
| sortDir | query | string | no |  |
| active | query | boolean | no |  |
| category | query | enum | no | one of: `STANDARD`, `DELUXE`, `SUITE`, `FAMILY` |
| keyword | query | string | no |  |

**Response `200`**: `data` is [`PageResponseRoomTypeResponse`](#pageresponseroomtyperesponse)


#### `POST /api/v1/room-types` — **ADMIN, SUPER_ADMIN**

**Request body — `CreateRoomTypeRequest`**

| Field | Type | Required | Notes |
| --- | --- | --- | --- |
| name | string | yes |  |
| category | enum | yes | one of: `STANDARD`, `DELUXE`, `SUITE`, `FAMILY` |
| description | string | no |  |
| basePrice | number | yes |  |
| maxOccupancy | int | yes |  |
| bedType | string | no |  |
| roomSize | number | no |  |
| active | boolean | no |  |

**Response `200`**: `data` is [`RoomTypeResponse`](#roomtyperesponse)


#### `GET /api/v1/room-types/{id}` — **Any authenticated user**

| Param | In | Type | Required | Notes |
| --- | --- | --- | --- | --- |
| id | path | int | yes |  |

**Response `200`**: `data` is [`RoomTypeResponse`](#roomtyperesponse)


#### `PUT /api/v1/room-types/{id}` — **ADMIN, SUPER_ADMIN**

| Param | In | Type | Required | Notes |
| --- | --- | --- | --- | --- |
| id | path | int | yes |  |

**Request body — `UpdateRoomTypeRequest`**

| Field | Type | Required | Notes |
| --- | --- | --- | --- |
| name | string | yes |  |
| category | enum | yes | one of: `STANDARD`, `DELUXE`, `SUITE`, `FAMILY` |
| description | string | no |  |
| basePrice | number | yes |  |
| maxOccupancy | int | yes |  |
| bedType | string | no |  |
| roomSize | number | no |  |

**Response `200`**: `data` is [`RoomTypeResponse`](#roomtyperesponse)


#### `PATCH /api/v1/room-types/{id}/active` — **ADMIN, SUPER_ADMIN**

| Param | In | Type | Required | Notes |
| --- | --- | --- | --- | --- |
| id | path | int | yes |  |

**Request body — `UpdateRoomTypeActiveRequest`**

| Field | Type | Required | Notes |
| --- | --- | --- | --- |
| active | boolean | yes |  |

**Response `200`**: `data` is [`RoomTypeResponse`](#roomtyperesponse)


#### `PUT /api/v1/room-types/{id}/facilities` — **ADMIN, SUPER_ADMIN**

| Param | In | Type | Required | Notes |
| --- | --- | --- | --- | --- |
| id | path | int | yes |  |

**Request body — `UpdateRoomTypeFacilitiesRequest`**

| Field | Type | Required | Notes |
| --- | --- | --- | --- |
| facilityIds | array[int] | yes |  |

**Response `200`**: `data` is [`RoomTypeResponse`](#roomtyperesponse)


#### `POST /api/v1/room-types/{id}/images` — **ADMIN, SUPER_ADMIN**

| Param | In | Type | Required | Notes |
| --- | --- | --- | --- | --- |
| id | path | int | yes |  |

**Request body — `RoomTypeImageRequest`**

| Field | Type | Required | Notes |
| --- | --- | --- | --- |
| imageUrl | string | yes |  |
| caption | string | no |  |
| displayOrder | int | no |  |
| primary | boolean | no |  |

**Response `200`**: `data` is [`RoomTypeImageResponse`](#roomtypeimageresponse)


#### `POST /api/v1/room-types/{id}/images/upload` — **ADMIN, SUPER_ADMIN**

| Param | In | Type | Required | Notes |
| --- | --- | --- | --- | --- |
| id | path | int | yes |  |
| caption | query | string | no |  |
| displayOrder | query | int | no |  |
| primary | query | boolean | no |  |

**Request body (`multipart/form-data`)**

| Field | Type | Required | Notes |
| --- | --- | --- | --- |
| file | string | yes | format: binary |

**Response `200`**: `data` is [`RoomTypeImageResponse`](#roomtypeimageresponse)


#### `DELETE /api/v1/room-types/{id}/images/{imageId}` — **ADMIN, SUPER_ADMIN**

| Param | In | Type | Required | Notes |
| --- | --- | --- | --- | --- |
| id | path | int | yes |  |
| imageId | path | int | yes |  |

**Response `200`**: `data` is null


#### `PATCH /api/v1/room-types/{id}/images/{imageId}` — **ADMIN, SUPER_ADMIN**

| Param | In | Type | Required | Notes |
| --- | --- | --- | --- | --- |
| id | path | int | yes |  |
| imageId | path | int | yes |  |

**Request body — `RoomTypeImageRequest`**

| Field | Type | Required | Notes |
| --- | --- | --- | --- |
| imageUrl | string | yes |  |
| caption | string | no |  |
| displayOrder | int | no |  |
| primary | boolean | no |  |

**Response `200`**: `data` is [`RoomTypeImageResponse`](#roomtypeimageresponse)


## Rooms

8 endpoint(s).

#### `GET /api/v1/rooms` — **STAFF, ADMIN, SUPER_ADMIN**

| Param | In | Type | Required | Notes |
| --- | --- | --- | --- | --- |
| page | query | int | no |  |
| size | query | int | no |  |
| sortBy | query | string | no |  |
| sortDir | query | string | no |  |
| roomNumber | query | string | no |  |
| roomTypeId | query | int | no |  |
| status | query | enum | no | one of: `READY`, `OCCUPIED`, `DIRTY`, `CLEANING`, `MAINTENANCE` |
| active | query | boolean | no |  |
| floorNumber | query | int | no |  |

**Response `200`**: `data` is [`PageResponseRoomResponse`](#pageresponseroomresponse)


#### `POST /api/v1/rooms` — **ADMIN, SUPER_ADMIN**

**Request body — `CreateRoomRequest`**

| Field | Type | Required | Notes |
| --- | --- | --- | --- |
| roomTypeId | int | yes |  |
| roomNumber | string | yes |  |
| floorNumber | int | no |  |
| notes | string | no |  |
| active | boolean | no |  |

**Response `200`**: `data` is [`RoomDetailResponse`](#roomdetailresponse)


#### `GET /api/v1/rooms/{id}` — **STAFF, ADMIN, SUPER_ADMIN**

| Param | In | Type | Required | Notes |
| --- | --- | --- | --- | --- |
| id | path | int | yes |  |

**Response `200`**: `data` is [`RoomDetailResponse`](#roomdetailresponse)


#### `PUT /api/v1/rooms/{id}` — **ADMIN, SUPER_ADMIN**

| Param | In | Type | Required | Notes |
| --- | --- | --- | --- | --- |
| id | path | int | yes |  |

**Request body — `UpdateRoomRequest`**

| Field | Type | Required | Notes |
| --- | --- | --- | --- |
| roomNumber | string | yes |  |
| floorNumber | int | no |  |
| notes | string | no |  |

**Response `200`**: `data` is [`RoomDetailResponse`](#roomdetailresponse)


#### `PATCH /api/v1/rooms/{id}/active` — **ADMIN, SUPER_ADMIN**

| Param | In | Type | Required | Notes |
| --- | --- | --- | --- | --- |
| id | path | int | yes |  |

**Request body — `UpdateRoomActiveRequest`**

| Field | Type | Required | Notes |
| --- | --- | --- | --- |
| active | boolean | yes |  |

**Response `200`**: `data` is [`RoomDetailResponse`](#roomdetailresponse)


#### `PATCH /api/v1/rooms/{id}/room-type` — **ADMIN, SUPER_ADMIN**

| Param | In | Type | Required | Notes |
| --- | --- | --- | --- | --- |
| id | path | int | yes |  |

**Request body — `UpdateRoomTypeAssignmentRequest`**

| Field | Type | Required | Notes |
| --- | --- | --- | --- |
| roomTypeId | int | yes |  |

**Response `200`**: `data` is [`RoomDetailResponse`](#roomdetailresponse)


#### `PATCH /api/v1/rooms/{id}/status` — **STAFF, ADMIN, SUPER_ADMIN**

| Param | In | Type | Required | Notes |
| --- | --- | --- | --- | --- |
| id | path | int | yes |  |

**Request body — `UpdateRoomStatusRequest`**

| Field | Type | Required | Notes |
| --- | --- | --- | --- |
| status | enum | yes | one of: `READY`, `OCCUPIED`, `DIRTY`, `CLEANING`, `MAINTENANCE` |
| reason | string | no |  |

**Response `200`**: `data` is [`RoomDetailResponse`](#roomdetailresponse)


#### `GET /api/v1/rooms/{id}/status-history` — **STAFF, ADMIN, SUPER_ADMIN**

| Param | In | Type | Required | Notes |
| --- | --- | --- | --- | --- |
| id | path | int | yes |  |

**Response `200`**: `data` is array of `RoomStatusHistoryResponse`


## Room Inventory

2 endpoint(s).

#### `GET /api/v1/room-inventory` — **Any authenticated user**

| Param | In | Type | Required | Notes |
| --- | --- | --- | --- | --- |
| roomTypeId | query | int | no |  |
| status | query | enum | no | one of: `READY`, `OCCUPIED`, `DIRTY`, `CLEANING`, `MAINTENANCE` |

**Response `200`**: `data` is array of `AvailableRoomResponse`


#### `GET /api/v1/room-inventory/{roomTypeId}` — **Any authenticated user**

| Param | In | Type | Required | Notes |
| --- | --- | --- | --- | --- |
| roomTypeId | path | int | yes |  |

**Response `200`**: `data` is array of `AvailableRoomResponse`


## Facilities

5 endpoint(s).

#### `GET /api/v1/facilities` — **Any authenticated user**

| Param | In | Type | Required | Notes |
| --- | --- | --- | --- | --- |
| active | query | boolean | no |  |
| keyword | query | string | no |  |

**Response `200`**: `data` is array of `FacilityResponse`


#### `POST /api/v1/facilities` — **ADMIN, SUPER_ADMIN**

**Request body — `CreateFacilityRequest`**

| Field | Type | Required | Notes |
| --- | --- | --- | --- |
| name | string | yes |  |
| description | string | no |  |
| icon | string | no |  |
| active | boolean | no |  |

**Response `200`**: `data` is [`FacilityResponse`](#facilityresponse)


#### `GET /api/v1/facilities/{id}` — **Any authenticated user**

| Param | In | Type | Required | Notes |
| --- | --- | --- | --- | --- |
| id | path | int | yes |  |

**Response `200`**: `data` is [`FacilityResponse`](#facilityresponse)


#### `PUT /api/v1/facilities/{id}` — **ADMIN, SUPER_ADMIN**

| Param | In | Type | Required | Notes |
| --- | --- | --- | --- | --- |
| id | path | int | yes |  |

**Request body — `UpdateFacilityRequest`**

| Field | Type | Required | Notes |
| --- | --- | --- | --- |
| name | string | yes |  |
| description | string | no |  |
| icon | string | no |  |

**Response `200`**: `data` is [`FacilityResponse`](#facilityresponse)


#### `PATCH /api/v1/facilities/{id}/active` — **ADMIN, SUPER_ADMIN**

| Param | In | Type | Required | Notes |
| --- | --- | --- | --- | --- |
| id | path | int | yes |  |

**Request body — `UpdateFacilityActiveRequest`**

| Field | Type | Required | Notes |
| --- | --- | --- | --- |
| active | boolean | yes |  |

**Response `200`**: `data` is [`FacilityResponse`](#facilityresponse)


## Reservations (Admin)

16 endpoint(s).

#### `GET /api/v1/reservations` — **STAFF, ADMIN, SUPER_ADMIN (FRONT_DESK)**

Search reservations for front desk

| Param | In | Type | Required | Notes |
| --- | --- | --- | --- | --- |
| page | query | int | no |  |
| size | query | int | no |  |
| sortBy | query | string | no |  |
| sortDir | query | string | no |  |
| bookingReference | query | string | no |  |
| guestName | query | string | no |  |
| contact | query | string | no |  |
| status | query | enum | no | one of: `PENDING`, `CONFIRMED`, `CHECKED_IN`, `CHECKED_OUT`, `CANCELED`, `COMPLETED`, `EXPIRED` |
| checkInDate | query | date | no |  |
| checkOutDate | query | date | no |  |

**Response `200`**: `data` is [`PageResponseFrontDeskReservationSummaryResponse`](#pageresponsefrontdeskreservationsummaryresponse)


#### `POST /api/v1/reservations` — **STAFF, ADMIN, SUPER_ADMIN (FRONT_DESK)**

Create a reservation

**Request body — `CreateReservationRequest`**

| Field | Type | Required | Notes |
| --- | --- | --- | --- |
| roomTypeId | int | yes |  |
| checkInDate | date | yes |  |
| checkOutDate | date | yes |  |
| adults | int | yes |  |
| children | int | no |  |
| roomQuantity | int | yes |  |
| guest | [ReservationGuestRequest](#reservationguestrequest) | yes |  |
| specialRequests | string | no |  |
| idempotencyKey | string | no |  |

**Response `200`**: `data` is [`ReservationResponse`](#reservationresponse)


#### `GET /api/v1/reservations/arrivals` — **STAFF, ADMIN, SUPER_ADMIN (FRONT_DESK)**

List expected arrivals for front desk

| Param | In | Type | Required | Notes |
| --- | --- | --- | --- | --- |
| page | query | int | no |  |
| size | query | int | no |  |
| sortBy | query | string | no |  |
| sortDir | query | string | no |  |
| date | query | date | no |  |

**Response `200`**: `data` is [`PageResponseFrontDeskReservationSummaryResponse`](#pageresponsefrontdeskreservationsummaryresponse)


#### `GET /api/v1/reservations/available-rooms` — **STAFF, ADMIN, SUPER_ADMIN (FRONT_DESK)**

List assignable physical rooms for front desk

| Param | In | Type | Required | Notes |
| --- | --- | --- | --- | --- |
| page | query | int | no |  |
| size | query | int | no |  |
| sortBy | query | string | no |  |
| sortDir | query | string | no |  |
| roomTypeId | query | int | no |  |
| roomNumber | query | string | no |  |
| floorNumber | query | int | no |  |

**Response `200`**: `data` is [`PageResponseRoomResponse`](#pageresponseroomresponse)


#### `GET /api/v1/reservations/departures` — **STAFF, ADMIN, SUPER_ADMIN (FRONT_DESK)**

List expected departures for front desk

| Param | In | Type | Required | Notes |
| --- | --- | --- | --- | --- |
| page | query | int | no |  |
| size | query | int | no |  |
| sortBy | query | string | no |  |
| sortDir | query | string | no |  |
| date | query | date | no |  |

**Response `200`**: `data` is [`PageResponseFrontDeskReservationSummaryResponse`](#pageresponsefrontdeskreservationsummaryresponse)


#### `GET /api/v1/reservations/eligible-check-ins` — **STAFF, ADMIN, SUPER_ADMIN (FRONT_DESK)**

List reservations eligible for check-in

| Param | In | Type | Required | Notes |
| --- | --- | --- | --- | --- |
| page | query | int | no |  |
| size | query | int | no |  |
| sortBy | query | string | no |  |
| sortDir | query | string | no |  |
| date | query | date | no |  |

**Response `200`**: `data` is [`PageResponseFrontDeskReservationSummaryResponse`](#pageresponsefrontdeskreservationsummaryresponse)


#### `GET /api/v1/reservations/in-house` — **STAFF, ADMIN, SUPER_ADMIN (FRONT_DESK)**

List active in-house stays

| Param | In | Type | Required | Notes |
| --- | --- | --- | --- | --- |
| page | query | int | no |  |
| size | query | int | no |  |
| sortBy | query | string | no |  |
| sortDir | query | string | no |  |
| date | query | date | no |  |

**Response `200`**: `data` is [`PageResponseFrontDeskReservationSummaryResponse`](#pageresponsefrontdeskreservationsummaryresponse)


#### `POST /api/v1/reservations/quote` — **Public**

Quote a reservation price

**Request body — `ReservationQuoteRequest`**

| Field | Type | Required | Notes |
| --- | --- | --- | --- |
| roomTypeId | int | yes |  |
| checkInDate | date | yes |  |
| checkOutDate | date | yes |  |
| adults | int | yes |  |
| children | int | no |  |
| roomQuantity | int | yes |  |

**Response `200`**: `data` is [`ReservationQuoteResponse`](#reservationquoteresponse)


#### `GET /api/v1/reservations/{bookingReference}` — **STAFF (FRONT_DESK|HOUSEKEEPING)**

Get reservation detail by booking reference

| Param | In | Type | Required | Notes |
| --- | --- | --- | --- | --- |
| bookingReference | path | string | yes |  |

**Response `200`**: `data` is [`ReservationDetailResponse`](#reservationdetailresponse)


#### `POST /api/v1/reservations/{bookingReference}/assign-room` — **STAFF, ADMIN, SUPER_ADMIN (FRONT_DESK)**

Assign a physical room to a confirmed reservation

| Param | In | Type | Required | Notes |
| --- | --- | --- | --- | --- |
| bookingReference | path | string | yes |  |

**Request body — `AssignRoomRequest`**

| Field | Type | Required | Notes |
| --- | --- | --- | --- |
| roomId | int | yes |  |
| notes | string | no |  |

**Response `200`**: `data` is [`FrontDeskStayResponse`](#frontdeskstayresponse)


#### `POST /api/v1/reservations/{bookingReference}/cancel` — **Any authenticated user**

Cancel a reservation

| Param | In | Type | Required | Notes |
| --- | --- | --- | --- | --- |
| bookingReference | path | string | yes |  |

**Response `200`**: `data` is [`ReservationDetailResponse`](#reservationdetailresponse)


#### `POST /api/v1/reservations/{bookingReference}/check-in` — **STAFF, ADMIN, SUPER_ADMIN (FRONT_DESK)**

Check in a confirmed reservation

| Param | In | Type | Required | Notes |
| --- | --- | --- | --- | --- |
| bookingReference | path | string | yes |  |

**Request body — `CheckInRequest`**

| Field | Type | Required | Notes |
| --- | --- | --- | --- |
| roomId | int | no |  |
| notes | string | no |  |

**Response `200`**: `data` is [`FrontDeskCheckInResponse`](#frontdeskcheckinresponse)


#### `POST /api/v1/reservations/{bookingReference}/check-out` — **STAFF, ADMIN, SUPER_ADMIN (FRONT_DESK)**

Check out a checked-in reservation

| Param | In | Type | Required | Notes |
| --- | --- | --- | --- | --- |
| bookingReference | path | string | yes |  |

**Request body — `CheckOutRequest`**

| Field | Type | Required | Notes |
| --- | --- | --- | --- |
| notes | string | no |  |

**Response `200`**: `data` is [`FrontDeskCheckOutResponse`](#frontdeskcheckoutresponse)


#### `POST /api/v1/reservations/{bookingReference}/complete` — **STAFF, ADMIN, SUPER_ADMIN (FRONT_DESK)**

Complete a checked-out reservation

| Param | In | Type | Required | Notes |
| --- | --- | --- | --- | --- |
| bookingReference | path | string | yes |  |

**Response `200`**: `data` is [`ReservationDetailResponse`](#reservationdetailresponse)


#### `POST /api/v1/reservations/{bookingReference}/confirm` — **STAFF, ADMIN, SUPER_ADMIN (FRONT_DESK)**

Confirm a pending reservation

| Param | In | Type | Required | Notes |
| --- | --- | --- | --- | --- |
| bookingReference | path | string | yes |  |

**Response `200`**: `data` is [`ReservationDetailResponse`](#reservationdetailresponse)


#### `GET /api/v1/reservations/{bookingReference}/stay` — **STAFF, ADMIN, SUPER_ADMIN (FRONT_DESK)**

View the room assigned to a reservation

| Param | In | Type | Required | Notes |
| --- | --- | --- | --- | --- |
| bookingReference | path | string | yes |  |

**Response `200`**: `data` is [`FrontDeskStayResponse`](#frontdeskstayresponse)


## Customer Reservations

5 endpoint(s).

#### `GET /api/v1/me/reservations` — **CUSTOMER**

List my reservations

| Param | In | Type | Required | Notes |
| --- | --- | --- | --- | --- |
| status | query | enum | no | one of: `PENDING`, `CONFIRMED`, `CHECKED_IN`, `CHECKED_OUT`, `CANCELED`, `COMPLETED`, `EXPIRED` |
| page | query | int | no | zero-based page index, default `0` |
| size | query | int | no | page size, default `20` |
| sort | query | string | no | e.g. `createdAt,desc` |

**Response `200`**: `data` is [`PageResponseMyReservationSummaryResponse`](#pageresponsemyreservationsummaryresponse)


#### `GET /api/v1/me/reservations/{bookingReference}` — **CUSTOMER**

Get my reservation detail

| Param | In | Type | Required | Notes |
| --- | --- | --- | --- | --- |
| bookingReference | path | string | yes |  |

**Response `200`**: `data` is [`MyReservationDetailResponse`](#myreservationdetailresponse)


#### `PATCH /api/v1/me/reservations/{bookingReference}` — **CUSTOMER**

Apply reservation modification

| Param | In | Type | Required | Notes |
| --- | --- | --- | --- | --- |
| bookingReference | path | string | yes |  |

**Request body — `UpdateReservationRequest`**

| Field | Type | Required | Notes |
| --- | --- | --- | --- |
| checkInDate | date | yes |  |
| checkOutDate | date | yes |  |
| adults | int | yes |  |
| children | int | yes |  |
| roomQuantity | int | yes |  |
| roomTypeId | int | no |  |
| specialRequests | string | no |  |
| reason | string | no |  |
| guest | [ReservationGuestRequest](#reservationguestrequest) | no |  |

**Response `200`**: `data` is [`BookingModificationResultResponse`](#bookingmodificationresultresponse)


#### `POST /api/v1/me/reservations/{bookingReference}/cancel` — **CUSTOMER**

Cancel my reservation

| Param | In | Type | Required | Notes |
| --- | --- | --- | --- | --- |
| bookingReference | path | string | yes |  |

**Request body — `CancelReservationRequest`**

| Field | Type | Required | Notes |
| --- | --- | --- | --- |
| reason | string | no |  |

**Response `200`**: `data` is [`BookingCancellationResultResponse`](#bookingcancellationresultresponse)


#### `POST /api/v1/me/reservations/{bookingReference}/modification-preview` — **CUSTOMER**

Preview reservation modification

| Param | In | Type | Required | Notes |
| --- | --- | --- | --- | --- |
| bookingReference | path | string | yes |  |

**Request body — `UpdateReservationRequest`**

| Field | Type | Required | Notes |
| --- | --- | --- | --- |
| checkInDate | date | yes |  |
| checkOutDate | date | yes |  |
| adults | int | yes |  |
| children | int | yes |  |
| roomQuantity | int | yes |  |
| roomTypeId | int | no |  |
| specialRequests | string | no |  |
| reason | string | no |  |
| guest | [ReservationGuestRequest](#reservationguestrequest) | no |  |

**Response `200`**: `data` is [`BookingModificationResultResponse`](#bookingmodificationresultresponse)


## Payments

12 endpoint(s).

#### `GET /api/v1/payments` — **Any authenticated user**

List payment history

| Param | In | Type | Required | Notes |
| --- | --- | --- | --- | --- |
| bookingReference | query | string | no |  |
| page | query | int | no | zero-based page index, default `0` |
| size | query | int | no | page size, default `20` |
| sort | query | string | no | e.g. `createdAt,desc` |

**Response `200`**: `data` is [`PageResponsePaymentResponse`](#pageresponsepaymentresponse)


#### `POST /api/v1/payments` — **STAFF, ADMIN, SUPER_ADMIN (FRONT_DESK)**

Record a cash or bank transfer payment

**Request body — `CreatePaymentRequest`**

| Field | Type | Required | Notes |
| --- | --- | --- | --- |
| bookingReference | string | yes |  |
| amount | number | yes |  |
| paymentMethod | enum | yes | CASH or BANK_TRANSFER. KHQR is retained for future integration.; one of: `CASH`, `BANK_TRANSFER`, `SIMULATED_ONLINE`, `KHQR` |
| paymentType | enum | yes | one of: `DEPOSIT`, `BALANCE` |
| transactionReference | string | no |  |
| idempotencyKey | string | yes | Client-generated UUID used to prevent duplicate payment records. |

**Response `200`**: `data` is [`PaymentResponse`](#paymentresponse)


#### `POST /api/v1/payments/nlbank/initiate` — **Any authenticated user**

Initiate an NL Bank sandbox payment (hosted checkout URL)

**Request body — `CreatePaymentIntentRequest`**

| Field | Type | Required | Notes |
| --- | --- | --- | --- |
| bookingReference | string | yes |  |
| amount | number | yes |  |
| paymentType | enum | yes | one of: `DEPOSIT`, `BALANCE` |
| paymentMethod | enum | no | NL Bank flows only: BANK_TRANSFER or KHQR. Ignored by the simulated flow.; one of: `CASH`, `BANK_TRANSFER`, `SIMULATED_ONLINE`, `KHQR` |
| idempotencyKey | string | yes | Client-generated UUID used to prevent duplicate payment intents. |

**Response `201`**: `data` is [`NLBankCheckoutResponse`](#nlbankcheckoutresponse)


#### `POST /api/v1/payments/nlbank/{paymentId}/verify` — **Any authenticated user**

Verify an NL Bank payment with the bank; marks paid only on a verified succeeded status

| Param | In | Type | Required | Notes |
| --- | --- | --- | --- | --- |
| paymentId | path | int | yes |  |

**Response `200`**: `data` is [`PaymentResponse`](#paymentresponse)


#### `GET /api/v1/payments/reservations/{bookingReference}` — **Any authenticated user**

List payments for a reservation

| Param | In | Type | Required | Notes |
| --- | --- | --- | --- | --- |
| bookingReference | path | string | yes |  |

**Response `200`**: `data` is array of `PaymentResponse`


#### `GET /api/v1/payments/reservations/{bookingReference}/balance` — **Any authenticated user**

Get the outstanding balance of a reservation

| Param | In | Type | Required | Notes |
| --- | --- | --- | --- | --- |
| bookingReference | path | string | yes |  |

**Response `200`**: `data` is [`ReservationBalanceResponse`](#reservationbalanceresponse)


#### `POST /api/v1/payments/simulated/initiate` — **Any authenticated user**

Initiate a simulated online payment intent

**Request body — `CreatePaymentIntentRequest`**

| Field | Type | Required | Notes |
| --- | --- | --- | --- |
| bookingReference | string | yes |  |
| amount | number | yes |  |
| paymentType | enum | yes | one of: `DEPOSIT`, `BALANCE` |
| paymentMethod | enum | no | NL Bank flows only: BANK_TRANSFER or KHQR. Ignored by the simulated flow.; one of: `CASH`, `BANK_TRANSFER`, `SIMULATED_ONLINE`, `KHQR` |
| idempotencyKey | string | yes | Client-generated UUID used to prevent duplicate payment intents. |

**Response `200`**: `data` is [`PaymentIntentResponse`](#paymentintentresponse)


#### `POST /api/v1/payments/simulated/{paymentId}/settle` — **Any authenticated user**

Settle a simulated online payment using a backend-decided result

| Param | In | Type | Required | Notes |
| --- | --- | --- | --- | --- |
| paymentId | path | int | yes |  |

**Request body — `SettlementRequest`**

| Field | Type | Required | Notes |
| --- | --- | --- | --- |
| simulationReference | string | yes |  |

**Response `200`**: `data` is [`PaymentResponse`](#paymentresponse)


#### `GET /api/v1/payments/{paymentId}` — **Any authenticated user**

Get payment detail

| Param | In | Type | Required | Notes |
| --- | --- | --- | --- | --- |
| paymentId | path | int | yes |  |

**Response `200`**: `data` is [`PaymentResponse`](#paymentresponse)


#### `GET /api/v1/payments/{paymentId}/receipt` — **Any authenticated user**

Get receipt for a payment

| Param | In | Type | Required | Notes |
| --- | --- | --- | --- | --- |
| paymentId | path | int | yes |  |

**Response `200`**: `data` is [`ReceiptResponse`](#receiptresponse)


#### `GET /api/v1/payments/{paymentId}/receipt/pdf` — **Any authenticated user**

Download a receipt as PDF

| Param | In | Type | Required | Notes |
| --- | --- | --- | --- | --- |
| paymentId | path | int | yes |  |

**Response `200`**: `data` is string


#### `POST /api/v1/payments/{paymentId}/status` — **STAFF, ADMIN, SUPER_ADMIN (FRONT_DESK)**

Update a payment through an authorized status workflow

| Param | In | Type | Required | Notes |
| --- | --- | --- | --- | --- |
| paymentId | path | int | yes |  |

**Request body — `UpdatePaymentStatusRequest`**

| Field | Type | Required | Notes |
| --- | --- | --- | --- |
| status | enum | yes | Payment status. SUCCESSFUL is the internal PAID state.; one of: `PENDING`, `SUCCESSFUL`, `FAILED`, `CANCELED`, `REVERSED`, `REFUNDED`, `PARTIALLY_REFUNDED` |
| reason | string | no |  |

**Response `200`**: `data` is [`PaymentResponse`](#paymentresponse)


## Receipts

2 endpoint(s).

#### `GET /api/v1/receipts/{receiptNumber}` — **Any authenticated user**

Get a receipt by receipt number

| Param | In | Type | Required | Notes |
| --- | --- | --- | --- | --- |
| receiptNumber | path | string | yes |  |

**Response `200`**: `data` is [`ReceiptResponse`](#receiptresponse)


#### `GET /api/v1/receipts/{receiptNumber}/pdf` — **Any authenticated user**

Download a receipt as PDF by receipt number

| Param | In | Type | Required | Notes |
| --- | --- | --- | --- | --- |
| receiptNumber | path | string | yes |  |

**Response `200`**: `data` is string


## Refunds

6 endpoint(s).

#### `GET /api/v1/refunds` — **Any authenticated user**

List refund request history

| Param | In | Type | Required | Notes |
| --- | --- | --- | --- | --- |
| bookingReference | query | string | no |  |
| page | query | int | no | zero-based page index, default `0` |
| size | query | int | no | page size, default `20` |
| sort | query | string | no | e.g. `createdAt,desc` |

**Response `200`**: `data` is [`PageResponseRefundResponse`](#pageresponserefundresponse)


#### `POST /api/v1/refunds` — **Any authenticated user**

Submit a refund request

**Request body — `CreateRefundRequest`**

| Field | Type | Required | Notes |
| --- | --- | --- | --- |
| bookingReference | string | yes |  |
| paymentId | int | yes |  |
| amount | number | yes |  |
| reason | string | yes |  |
| requestKey | string | yes | Client-generated UUID used to prevent duplicate refund requests. |

**Response `200`**: `data` is [`RefundResponse`](#refundresponse)


#### `GET /api/v1/refunds/{refundId}` — **Any authenticated user**

Get refund request detail

| Param | In | Type | Required | Notes |
| --- | --- | --- | --- | --- |
| refundId | path | int | yes |  |

**Response `200`**: `data` is [`RefundResponse`](#refundresponse)


#### `POST /api/v1/refunds/{refundId}/approve` — **ADMIN, SUPER_ADMIN**

Approve a pending refund request

| Param | In | Type | Required | Notes |
| --- | --- | --- | --- | --- |
| refundId | path | int | yes |  |

**Request body — `RefundDecisionRequest`**

| Field | Type | Required | Notes |
| --- | --- | --- | --- |
| reason | string | no |  |
| refundReference | string | no |  |

**Response `200`**: `data` is [`RefundResponse`](#refundresponse)


#### `POST /api/v1/refunds/{refundId}/process` — **ADMIN, SUPER_ADMIN**

Process an approved refund request

| Param | In | Type | Required | Notes |
| --- | --- | --- | --- | --- |
| refundId | path | int | yes |  |

**Request body — `RefundDecisionRequest`**

| Field | Type | Required | Notes |
| --- | --- | --- | --- |
| reason | string | no |  |
| refundReference | string | no |  |

**Response `200`**: `data` is [`RefundResponse`](#refundresponse)


#### `POST /api/v1/refunds/{refundId}/reject` — **ADMIN, SUPER_ADMIN**

Reject a pending refund request

| Param | In | Type | Required | Notes |
| --- | --- | --- | --- | --- |
| refundId | path | int | yes |  |

**Request body — `RefundDecisionRequest`**

| Field | Type | Required | Notes |
| --- | --- | --- | --- |
| reason | string | no |  |
| refundReference | string | no |  |

**Response `200`**: `data` is [`RefundResponse`](#refundresponse)


## Front Desk

1 endpoint(s).

#### `POST /api/v1/front-desk/reservations` — **STAFF, ADMIN, SUPER_ADMIN (FRONT_DESK)**

Create a reservation on behalf of a guest

**Request body — `CreateReservationRequest`**

| Field | Type | Required | Notes |
| --- | --- | --- | --- |
| roomTypeId | int | yes |  |
| checkInDate | date | yes |  |
| checkOutDate | date | yes |  |
| adults | int | yes |  |
| children | int | no |  |
| roomQuantity | int | yes |  |
| guest | [ReservationGuestRequest](#reservationguestrequest) | yes |  |
| specialRequests | string | no |  |
| idempotencyKey | string | no |  |

**Response `200`**: `data` is [`ReservationResponse`](#reservationresponse)


## Housekeeping

8 endpoint(s).

#### `GET /api/v1/housekeeping/rooms-to-clean` — **STAFF, ADMIN, SUPER_ADMIN (FRONT_DESK|HOUSEKEEPING)**

Rooms requiring cleaning (DIRTY) with open-task info

| Param | In | Type | Required | Notes |
| --- | --- | --- | --- | --- |
| page | query | int | no | zero-based page index, default `0` |
| size | query | int | no | page size, default `20` |
| sort | query | string | no | e.g. `createdAt,desc` |

**Response `200`**: `data` is [`PageResponseRoomToCleanResponse`](#pageresponseroomtocleanresponse)


#### `GET /api/v1/housekeeping/tasks` — **STAFF, ADMIN, SUPER_ADMIN (FRONT_DESK|HOUSEKEEPING)**

List cleaning tasks (filter by status, assignee, room; history via status=COMPLETED)

| Param | In | Type | Required | Notes |
| --- | --- | --- | --- | --- |
| status | query | enum | no | one of: `PENDING`, `ASSIGNED`, `IN_PROGRESS`, `COMPLETED`, `CANCELED` |
| assignedToUserId | query | int | no |  |
| roomId | query | int | no |  |
| page | query | int | no | zero-based page index, default `0` |
| size | query | int | no | page size, default `20` |
| sort | query | string | no | e.g. `createdAt,desc` |

**Response `200`**: `data` is [`PageResponseCleaningTaskResponse`](#pageresponsecleaningtaskresponse)


#### `POST /api/v1/housekeeping/tasks` — **STAFF, ADMIN, SUPER_ADMIN (FRONT_DESK)**

Create a cleaning task for a DIRTY room

**Request body — `CreateCleaningTaskRequest`**

| Field | Type | Required | Notes |
| --- | --- | --- | --- |
| roomId | int | yes |  |
| taskDescription | string | no |  |
| assignedToUserId | int | no |  |

**Response `200`**: `data` is [`CleaningTaskResponse`](#cleaningtaskresponse)


#### `GET /api/v1/housekeeping/tasks/{taskId}` — **STAFF, ADMIN, SUPER_ADMIN (FRONT_DESK|HOUSEKEEPING)**

Get cleaning task details

| Param | In | Type | Required | Notes |
| --- | --- | --- | --- | --- |
| taskId | path | int | yes |  |

**Response `200`**: `data` is [`CleaningTaskResponse`](#cleaningtaskresponse)


#### `POST /api/v1/housekeeping/tasks/{taskId}/assign` — **STAFF, ADMIN, SUPER_ADMIN (FRONT_DESK)**

Assign a cleaning task to housekeeping staff

| Param | In | Type | Required | Notes |
| --- | --- | --- | --- | --- |
| taskId | path | int | yes |  |

**Request body — `AssignCleaningTaskRequest`**

| Field | Type | Required | Notes |
| --- | --- | --- | --- |
| staffUserId | int | yes |  |

**Response `200`**: `data` is [`CleaningTaskResponse`](#cleaningtaskresponse)


#### `POST /api/v1/housekeeping/tasks/{taskId}/cancel` — **STAFF, ADMIN, SUPER_ADMIN (FRONT_DESK)**

Cancel an open cleaning task

| Param | In | Type | Required | Notes |
| --- | --- | --- | --- | --- |
| taskId | path | int | yes |  |

**Response `200`**: `data` is [`CleaningTaskResponse`](#cleaningtaskresponse)


#### `POST /api/v1/housekeeping/tasks/{taskId}/complete` — **STAFF, ADMIN, SUPER_ADMIN (HOUSEKEEPING)**

Record cleaning task completion

| Param | In | Type | Required | Notes |
| --- | --- | --- | --- | --- |
| taskId | path | int | yes |  |

**Response `200`**: `data` is [`CleaningTaskResponse`](#cleaningtaskresponse)


#### `POST /api/v1/housekeeping/tasks/{taskId}/start` — **STAFF, ADMIN, SUPER_ADMIN (HOUSEKEEPING)**

Start an assigned cleaning task

| Param | In | Type | Required | Notes |
| --- | --- | --- | --- | --- |
| taskId | path | int | yes |  |

**Response `200`**: `data` is [`CleaningTaskResponse`](#cleaningtaskresponse)


## Staff Service Requests

7 endpoint(s).

#### `GET /api/v1/staff/service-requests` — **STAFF, ADMIN, SUPER_ADMIN (FRONT_DESK|HOUSEKEEPING)**

List service requests for staff

| Param | In | Type | Required | Notes |
| --- | --- | --- | --- | --- |
| status | query | enum | no | one of: `REQUESTED`, `ACKNOWLEDGED`, `IN_PROGRESS`, `COMPLETED`, `CANCELED` |
| category | query | string | no |  |
| assignedToUserId | query | int | no |  |
| reservationId | query | int | no |  |
| page | query | int | no | zero-based page index, default `0` |
| size | query | int | no | page size, default `20` |
| sort | query | string | no | e.g. `createdAt,desc` |

**Response `200`**: `data` is [`PageResponseServiceRequestResponse`](#pageresponseservicerequestresponse)


#### `GET /api/v1/staff/service-requests/{requestId}` — **STAFF, ADMIN, SUPER_ADMIN (FRONT_DESK|HOUSEKEEPING)**

Get a service request for staff

| Param | In | Type | Required | Notes |
| --- | --- | --- | --- | --- |
| requestId | path | int | yes |  |

**Response `200`**: `data` is [`ServiceRequestResponse`](#servicerequestresponse)


#### `POST /api/v1/staff/service-requests/{requestId}/acknowledge` — **STAFF, ADMIN, SUPER_ADMIN (FRONT_DESK|HOUSEKEEPING)**

Acknowledge a service request

| Param | In | Type | Required | Notes |
| --- | --- | --- | --- | --- |
| requestId | path | int | yes |  |

**Response `200`**: `data` is [`ServiceRequestResponse`](#servicerequestresponse)


#### `PATCH /api/v1/staff/service-requests/{requestId}/assign` — **STAFF, ADMIN, SUPER_ADMIN (FRONT_DESK|HOUSEKEEPING)**

Assign a service request

| Param | In | Type | Required | Notes |
| --- | --- | --- | --- | --- |
| requestId | path | int | yes |  |

**Request body — `AssignServiceRequest`**

| Field | Type | Required | Notes |
| --- | --- | --- | --- |
| assignedToUserId | int | yes |  |

**Response `200`**: `data` is [`ServiceRequestResponse`](#servicerequestresponse)


#### `POST /api/v1/staff/service-requests/{requestId}/cancel` — **STAFF, ADMIN, SUPER_ADMIN (FRONT_DESK|HOUSEKEEPING)**

Cancel a service request

| Param | In | Type | Required | Notes |
| --- | --- | --- | --- | --- |
| requestId | path | int | yes |  |

**Request body — `CancelServiceRequest`**

| Field | Type | Required | Notes |
| --- | --- | --- | --- |
| resolutionNotes | string | no |  |

**Response `200`**: `data` is [`ServiceRequestResponse`](#servicerequestresponse)


#### `POST /api/v1/staff/service-requests/{requestId}/complete` — **STAFF, ADMIN, SUPER_ADMIN (FRONT_DESK|HOUSEKEEPING)**

Complete a service request

| Param | In | Type | Required | Notes |
| --- | --- | --- | --- | --- |
| requestId | path | int | yes |  |

**Request body — `CompleteServiceRequest`**

| Field | Type | Required | Notes |
| --- | --- | --- | --- |
| resolutionNotes | string | yes |  |

**Response `200`**: `data` is [`ServiceRequestResponse`](#servicerequestresponse)


#### `POST /api/v1/staff/service-requests/{requestId}/start` — **STAFF, ADMIN, SUPER_ADMIN (FRONT_DESK|HOUSEKEEPING)**

Start a service request

| Param | In | Type | Required | Notes |
| --- | --- | --- | --- | --- |
| requestId | path | int | yes |  |

**Response `200`**: `data` is [`ServiceRequestResponse`](#servicerequestresponse)


## Customer Service Requests

3 endpoint(s).

#### `GET /api/v1/service-requests` — **CUSTOMER**

List my service requests

| Param | In | Type | Required | Notes |
| --- | --- | --- | --- | --- |
| status | query | enum | no | one of: `REQUESTED`, `ACKNOWLEDGED`, `IN_PROGRESS`, `COMPLETED`, `CANCELED` |
| page | query | int | no | zero-based page index, default `0` |
| size | query | int | no | page size, default `20` |
| sort | query | string | no | e.g. `createdAt,desc` |

**Response `200`**: `data` is [`PageResponseServiceRequestResponse`](#pageresponseservicerequestresponse)


#### `POST /api/v1/service-requests` — **CUSTOMER**

Create a guest service request

**Request body — `CreateServiceRequest`**

| Field | Type | Required | Notes |
| --- | --- | --- | --- |
| reservationId | int | no |  |
| category | string | yes |  |
| title | string | yes |  |
| description | string | no |  |

**Response `201`**: `data` is [`ServiceRequestResponse`](#servicerequestresponse)


#### `GET /api/v1/service-requests/{requestId}` — **CUSTOMER**

Get my service request detail

| Param | In | Type | Required | Notes |
| --- | --- | --- | --- | --- |
| requestId | path | int | yes |  |

**Response `200`**: `data` is [`ServiceRequestResponse`](#servicerequestresponse)


## Reviews

3 endpoint(s).

#### `POST /api/v1/reviews` — **CUSTOMER**

Submit a review for a completed stay

**Request body — `CreateReviewRequest`**

| Field | Type | Required | Notes |
| --- | --- | --- | --- |
| bookingReference | string | no |  |
| reservationId | int | no |  |
| rating | int | yes |  |
| comment | string | no |  |

**Response `201`**: `data` is [`ReviewResponse`](#reviewresponse)


#### `GET /api/v1/reviews/mine` — **CUSTOMER**

List my reviews

| Param | In | Type | Required | Notes |
| --- | --- | --- | --- | --- |
| page | query | int | no | zero-based page index, default `0` |
| size | query | int | no | page size, default `20` |
| sort | query | string | no | e.g. `createdAt,desc` |

**Response `200`**: `data` is [`PageResponseReviewResponse`](#pageresponsereviewresponse)


#### `GET /api/v1/reviews/public` — **Public**

List published public reviews

| Param | In | Type | Required | Notes |
| --- | --- | --- | --- | --- |
| page | query | int | no | zero-based page index, default `0` |
| size | query | int | no | page size, default `20` |
| sort | query | string | no | e.g. `createdAt,desc` |

**Response `200`**: `data` is [`PageResponsePublicReviewResponse`](#pageresponsepublicreviewresponse)


## Staff Review Moderation

3 endpoint(s).

#### `GET /api/v1/staff/reviews` — **ADMIN, SUPER_ADMIN**

List reviews waiting for moderation

| Param | In | Type | Required | Notes |
| --- | --- | --- | --- | --- |
| page | query | int | no | zero-based page index, default `0` |
| size | query | int | no | page size, default `20` |
| sort | query | string | no | e.g. `createdAt,desc` |

**Response `200`**: `data` is [`PageResponseReviewResponse`](#pageresponsereviewresponse)


#### `POST /api/v1/staff/reviews/{reviewId}/hide` — **ADMIN, SUPER_ADMIN**

Hide a published review

| Param | In | Type | Required | Notes |
| --- | --- | --- | --- | --- |
| reviewId | path | int | yes |  |

**Response `200`**: `data` is [`ReviewResponse`](#reviewresponse)


#### `POST /api/v1/staff/reviews/{reviewId}/publish` — **ADMIN, SUPER_ADMIN**

Publish a review

| Param | In | Type | Required | Notes |
| --- | --- | --- | --- | --- |
| reviewId | path | int | yes |  |

**Response `200`**: `data` is [`ReviewResponse`](#reviewresponse)


## Customer Profile

4 endpoint(s).

#### `GET /api/v1/me/profile` — **CUSTOMER**

Get current customer profile

**Response `200`**: `data` is [`MyProfileResponse`](#myprofileresponse)


#### `PUT /api/v1/me/profile` — **CUSTOMER**

Update current customer profile

**Request body — `UpdateProfileRequest`**

| Field | Type | Required | Notes |
| --- | --- | --- | --- |
| fullName | string | yes |  |
| phone | string | yes |  |
| profileImage | string | no |  |

**Response `200`**: `data` is [`MyProfileResponse`](#myprofileresponse)


#### `DELETE /api/v1/me/profile/image` — **CUSTOMER**

Delete current customer profile image

**Response `200`**: `data` is [`MyProfileResponse`](#myprofileresponse)


#### `POST /api/v1/me/profile/image` — **CUSTOMER**

Upload current customer profile image

**Request body (`multipart/form-data`)**

| Field | Type | Required | Notes |
| --- | --- | --- | --- |
| file | string | yes | format: binary |

**Response `200`**: `data` is [`MyProfileResponse`](#myprofileresponse)


## Customer Account

1 endpoint(s).

#### `DELETE /api/v1/me/account` — **CUSTOMER**

Deactivate current customer account

**Request body — `DeactivateAccountRequest`**

| Field | Type | Required | Notes |
| --- | --- | --- | --- |
| password | string | yes |  |

**Response `200`**: `data` is null


## Notifications

8 endpoint(s).

#### `GET /api/v1/notifications` — **Any authenticated user**

List my notifications

| Param | In | Type | Required | Notes |
| --- | --- | --- | --- | --- |
| read | query | boolean | no |  |
| page | query | int | no | zero-based page index, default `0` |
| size | query | int | no | page size, default `20` |
| sort | query | string | no | e.g. `createdAt,desc` |

**Response `200`**: `data` is [`PageResponseNotificationResponse`](#pageresponsenotificationresponse)


#### `PATCH /api/v1/notifications/read-all` — **Any authenticated user**

Mark all notifications as read

**Response `200`**: `data` is null


#### `GET /api/v1/notifications/stream` — **Any authenticated user**

Realtime notification stream (SSE) — Server-Sent Events stream. Connect with an authenticated GET; events: `connected` (on open), `notification` (JSON NotificationResponse payload). Send the JWT via the Authorization header (use fetch + ReadableStream, not EventSource).

**Response `200`**: `data` is [`SseEmitter`](#sseemitter)


#### `DELETE /api/v1/notifications/telegram` — **Any authenticated user**

Unlink my Telegram chat

**Response `200`**: `data` is [`TelegramStatusResponse`](#telegramstatusresponse)


#### `GET /api/v1/notifications/telegram` — **Any authenticated user**

Get my Telegram notification settings

**Response `200`**: `data` is [`TelegramStatusResponse`](#telegramstatusresponse)


#### `POST /api/v1/notifications/telegram` — **Any authenticated user**

Link my Telegram chat for notifications — chatId is the numeric id of the user's chat with the bot (e.g. from @userinfobot).

**Request body — `ConnectTelegramRequest`**

| Field | Type | Required | Notes |
| --- | --- | --- | --- |
| chatId | int | yes |  |

**Response `200`**: `data` is [`TelegramStatusResponse`](#telegramstatusresponse)


#### `GET /api/v1/notifications/unread-count` — **Any authenticated user**

Get my unread notification count

**Response `200`**: `data` is [`UnreadNotificationCountResponse`](#unreadnotificationcountresponse)


#### `PATCH /api/v1/notifications/{notificationId}/read` — **Any authenticated user**

Mark one notification as read

| Param | In | Type | Required | Notes |
| --- | --- | --- | --- | --- |
| notificationId | path | int | yes |  |

**Response `200`**: `data` is [`NotificationResponse`](#notificationresponse)


## Admin Dashboard

4 endpoint(s).

#### `GET /api/v1/dashboard/reservations` — **ADMIN, SUPER_ADMIN**

Reservation counts, today's arrivals/departures, active stays

**Response `200`**: `data` is [`ReservationSummaryResponse`](#reservationsummaryresponse)


#### `GET /api/v1/dashboard/rooms` — **ADMIN, SUPER_ADMIN**

Room counts by status

**Response `200`**: `data` is [`RoomSummaryResponse`](#roomsummaryresponse)


#### `GET /api/v1/dashboard/staff` — **ADMIN, SUPER_ADMIN**

Staff counts by role and duty

**Response `200`**: `data` is [`StaffSummaryResponse`](#staffsummaryresponse)


#### `GET /api/v1/dashboard/summary` — **ADMIN, SUPER_ADMIN**

Full operational snapshot: rooms, staff, reservations, requests

**Response `200`**: `data` is [`DashboardSummaryResponse`](#dashboardsummaryresponse)


## Reports

7 endpoint(s).

#### `GET /api/v1/reports/inventory` — **ADMIN, SUPER_ADMIN**

Room inventory summary — Current room counts by status and per room type.

**Response `200`**: `data` is [`InventoryReportResponse`](#inventoryreportresponse)


#### `GET /api/v1/reports/occupancy` — **ADMIN, SUPER_ADMIN**

Current occupancy snapshot — Occupied share of active rooms, overall and per room type.

**Response `200`**: `data` is [`OccupancyReportResponse`](#occupancyreportresponse)


#### `GET /api/v1/reports/payments` — **ADMIN, SUPER_ADMIN**

Payment summary by status and method — All payments created in the period.

| Param | In | Type | Required | Notes |
| --- | --- | --- | --- | --- |
| from | query | date-time | no |  |
| to | query | date-time | no |  |

**Response `200`**: `data` is [`PaymentReportResponse`](#paymentreportresponse)


#### `GET /api/v1/reports/refunds` — **ADMIN, SUPER_ADMIN**

Refund summary by status — All refund requests created in the period.

| Param | In | Type | Required | Notes |
| --- | --- | --- | --- | --- |
| from | query | date-time | no |  |
| to | query | date-time | no |  |

**Response `200`**: `data` is [`RefundReportResponse`](#refundreportresponse)


#### `GET /api/v1/reports/reservations` — **ADMIN, SUPER_ADMIN**

Reservation counts by status — Reservations created in the period.

| Param | In | Type | Required | Notes |
| --- | --- | --- | --- | --- |
| from | query | date-time | no |  |
| to | query | date-time | no |  |

**Response `200`**: `data` is [`ReservationReportResponse`](#reservationreportresponse)


#### `GET /api/v1/reports/revenue` — **ADMIN, SUPER_ADMIN**

Revenue report — Net revenue = collected payments (SUCCESSFUL / PARTIALLY_REFUNDED / REFUNDED by paidAt) minus processed refunds (by completedAt). Reservations are NOT counted as revenue.

| Param | In | Type | Required | Notes |
| --- | --- | --- | --- | --- |
| from | query | date-time | no | Inclusive start (ISO date-time) |
| to | query | date-time | no | Exclusive end (ISO date-time) |

**Response `200`**: `data` is [`RevenueReportResponse`](#revenuereportresponse)


#### `GET /api/v1/reports/staff` — **ADMIN, SUPER_ADMIN**

Staff account summary — Staff counts by role and duty.

**Response `200`**: `data` is [`StaffSummaryResponse`](#staffsummaryresponse)


## Audit Logs

2 endpoint(s).

#### `GET /api/v1/audits` — **SUPER_ADMIN**

List and filter audit logs — Requires SUPER_ADMIN. Filter by actor, action, entity type, entity id and creation time range.

| Param | In | Type | Required | Notes |
| --- | --- | --- | --- | --- |
| actorId | query | int | no | Actor user id |
| action | query | string | no | Exact action, e.g. PAYMENT_RECORDED |
| entityType | query | string | no | Entity type, e.g. Payment, Reservation, User |
| entityId | query | int | no | Affected record id |
| from | query | date-time | no | Inclusive start of created-at range (ISO date-time) |
| to | query | date-time | no | Exclusive end of created-at range (ISO date-time) |
| page | query | int | no | zero-based page index, default `0` |
| size | query | int | no | page size, default `20` |
| sort | query | string | no | e.g. `createdAt,desc` |

**Response `200`**: `data` is [`PageResponseAuditLogResponse`](#pageresponseauditlogresponse)


#### `GET /api/v1/audits/{auditId}` — **SUPER_ADMIN**

Get a single audit log entry

| Param | In | Type | Required | Notes |
| --- | --- | --- | --- | --- |
| auditId | path | int | yes |  |

**Response `200`**: `data` is [`AuditLogResponse`](#auditlogresponse)


## System Settings

2 endpoint(s).

#### `GET /api/v1/system-settings` — **SUPER_ADMIN**

Get system settings and configuration status — Returns stored settings plus email and payment configuration status. Secret keys, passwords and SMTP credentials are never included.

**Response `200`**: `data` is [`SystemSettingsResponse`](#systemsettingsresponse)


#### `PUT /api/v1/system-settings/{settingKey}` — **SUPER_ADMIN**

Update an existing system setting — Updates the value of an existing setting key. Sensitive keys (password/secret/token/api-key) are rejected. Creating new keys is not allowed.

| Param | In | Type | Required | Notes |
| --- | --- | --- | --- | --- |
| settingKey | path | string | yes |  |

**Request body — `UpdateSystemSettingRequest`**

| Field | Type | Required | Notes |
| --- | --- | --- | --- |
| settingValue | object | yes |  |

**Response `200`**: `data` is [`SystemSettingResponse`](#systemsettingresponse)


## Staff Management

11 endpoint(s).

#### `GET /api/v1/users/hotel-admins` — **SUPER_ADMIN**

List hotel admin accounts — Requires SUPER_ADMIN.

| Param | In | Type | Required | Notes |
| --- | --- | --- | --- | --- |
| active | query | boolean | no |  |
| page | query | int | no | zero-based page index, default `0` |
| size | query | int | no | page size, default `20` |
| sort | query | string | no | e.g. `createdAt,desc` |

**Response `200`**: `data` is [`PageResponseUserResponse`](#pageresponseuserresponse)


#### `POST /api/v1/users/hotel-admins` — **SUPER_ADMIN**

Create a hotel admin account — Requires SUPER_ADMIN. The role is always ADMIN; arbitrary roles cannot be requested.

**Request body — `CreateHotelAdminRequest`**

| Field | Type | Required | Notes |
| --- | --- | --- | --- |
| fullName | string | yes |  |
| email | string | yes |  |
| phone | string | yes |  |
| password | string | yes |  |

**Response `200`**: `data` is [`UserResponse`](#userresponse)


#### `GET /api/v1/users/hotel-admins/{userId}` — **SUPER_ADMIN**

Get a hotel admin account and its status — Requires SUPER_ADMIN.

| Param | In | Type | Required | Notes |
| --- | --- | --- | --- | --- |
| userId | path | int | yes |  |

**Response `200`**: `data` is [`UserResponse`](#userresponse)


#### `PATCH /api/v1/users/hotel-admins/{userId}` — **SUPER_ADMIN**

Update hotel admin information — Requires SUPER_ADMIN.

| Param | In | Type | Required | Notes |
| --- | --- | --- | --- | --- |
| userId | path | int | yes |  |

**Request body — `UpdateHotelAdminRequest`**

| Field | Type | Required | Notes |
| --- | --- | --- | --- |
| fullName | string | no |  |
| phone | string | no |  |

**Response `200`**: `data` is [`UserResponse`](#userresponse)


#### `PATCH /api/v1/users/hotel-admins/{userId}/active` — **SUPER_ADMIN**

Activate or deactivate a hotel admin account — Requires SUPER_ADMIN.

| Param | In | Type | Required | Notes |
| --- | --- | --- | --- | --- |
| userId | path | int | yes |  |

**Request body — `UpdateStaffActiveRequest`**

| Field | Type | Required | Notes |
| --- | --- | --- | --- |
| active | boolean | yes |  |

**Response `200`**: `data` is [`UserResponse`](#userresponse)


#### `GET /api/v1/users/staff` — **ADMIN, SUPER_ADMIN**

List staff accounts with optional filters

| Param | In | Type | Required | Notes |
| --- | --- | --- | --- | --- |
| role | query | enum | no | one of: `CUSTOMER`, `STAFF`, `ADMIN`, `SUPER_ADMIN` |
| staffDuty | query | enum | no | one of: `FRONT_DESK`, `HOUSEKEEPING` |
| active | query | boolean | no |  |
| search | query | string | no |  |
| page | query | int | no | zero-based page index, default `0` |
| size | query | int | no | page size, default `20` |
| sort | query | string | no | e.g. `createdAt,desc` |

**Response `200`**: `data` is [`PageResponseUserResponse`](#pageresponseuserresponse)


#### `POST /api/v1/users/staff` — **ADMIN, SUPER_ADMIN**

Create a staff account (STAFF role requires staffDuty)

**Request body — `CreateStaffRequest`**

| Field | Type | Required | Notes |
| --- | --- | --- | --- |
| fullName | string | yes |  |
| email | string | yes |  |
| phone | string | yes |  |
| password | string | yes |  |
| role | enum | yes | one of: `CUSTOMER`, `STAFF`, `ADMIN`, `SUPER_ADMIN` |
| staffDuty | enum | no | one of: `FRONT_DESK`, `HOUSEKEEPING` |

**Response `200`**: `data` is [`UserResponse`](#userresponse)


#### `GET /api/v1/users/staff/{userId}` — **ADMIN, SUPER_ADMIN**

Get a staff account by id

| Param | In | Type | Required | Notes |
| --- | --- | --- | --- | --- |
| userId | path | int | yes |  |

**Response `200`**: `data` is [`UserResponse`](#userresponse)


#### `PATCH /api/v1/users/staff/{userId}` — **ADMIN, SUPER_ADMIN**

Update staff information and/or assign duty

| Param | In | Type | Required | Notes |
| --- | --- | --- | --- | --- |
| userId | path | int | yes |  |

**Request body — `UpdateStaffRequest`**

| Field | Type | Required | Notes |
| --- | --- | --- | --- |
| fullName | string | no |  |
| phone | string | no |  |
| staffDuty | enum | no | one of: `FRONT_DESK`, `HOUSEKEEPING` |

**Response `200`**: `data` is [`UserResponse`](#userresponse)


#### `PATCH /api/v1/users/staff/{userId}/active` — **ADMIN, SUPER_ADMIN**

Activate or deactivate a staff account

| Param | In | Type | Required | Notes |
| --- | --- | --- | --- | --- |
| userId | path | int | yes |  |

**Request body — `UpdateStaffActiveRequest`**

| Field | Type | Required | Notes |
| --- | --- | --- | --- |
| active | boolean | yes |  |

**Response `200`**: `data` is [`UserResponse`](#userresponse)


#### `POST /api/v1/users/staff/{userId}/password-reset` — **ADMIN, SUPER_ADMIN**

Trigger password-reset email for a staff account

| Param | In | Type | Required | Notes |
| --- | --- | --- | --- | --- |
| userId | path | int | yes |  |

**Response `200`**: `data` is null


## Data models

Field tables for every object referenced by the endpoints above (the envelope itself is described in *Response envelope*).

### `AssignCleaningTaskRequest`

| Field | Type | Required | Notes |
| --- | --- | --- | --- |
| staffUserId | int | yes |  |

### `AssignRoomRequest`

| Field | Type | Required | Notes |
| --- | --- | --- | --- |
| roomId | int | yes |  |
| notes | string | no |  |

### `AssignServiceRequest`

| Field | Type | Required | Notes |
| --- | --- | --- | --- |
| assignedToUserId | int | yes |  |

### `AuditLogResponse`

| Field | Type | Required | Notes |
| --- | --- | --- | --- |
| id | int | no |  |
| actorId | int | no |  |
| actorName | string | no |  |
| actorEmail | string | no |  |
| action | string | no |  |
| entityType | string | no |  |
| entityId | int | no |  |
| oldValues | object | no |  |
| newValues | object | no |  |
| details | string | no |  |
| ipAddress | string | no |  |
| createdAt | date-time | no |  |

### `AuthUserResponse`

| Field | Type | Required | Notes |
| --- | --- | --- | --- |
| id | int | no |  |
| fullName | string | no |  |
| email | string | no |  |
| phone | string | no |  |
| role | enum | no | one of: `CUSTOMER`, `STAFF`, `ADMIN`, `SUPER_ADMIN` |
| staffDuty | enum | no | one of: `FRONT_DESK`, `HOUSEKEEPING` |
| emailVerified | boolean | no |  |

### `AvailabilityInfoResponse`

| Field | Type | Required | Notes |
| --- | --- | --- | --- |
| roomTypeId | int | no |  |
| checkInDate | date | no |  |
| checkOutDate | date | no |  |
| eligibleRooms | int | no |  |
| blockingRoomQuantity | int | no |  |
| availableRooms | int | no |  |

### `AvailabilitySearchResponse`

| Field | Type | Required | Notes |
| --- | --- | --- | --- |
| checkInDate | date | no |  |
| checkOutDate | date | no |  |
| adults | int | no |  |
| children | int | no |  |
| requestedRooms | int | no |  |
| totalNights | int | no |  |
| roomTypes | array[AvailableRoomTypeResponse] | no |  |

### `AvailableRoomTypeResponse`

| Field | Type | Required | Notes |
| --- | --- | --- | --- |
| roomType | [RoomTypeResponse](#roomtyperesponse) | no |  |
| availableRooms | int | no |  |
| price | [PriceBreakdownResponse](#pricebreakdownresponse) | no |  |

### `BookingCancellationResultResponse`

| Field | Type | Required | Notes |
| --- | --- | --- | --- |
| bookingReference | string | no |  |
| applied | boolean | no |  |
| status | enum | no | one of: `PENDING`, `CONFIRMED`, `CHECKED_IN`, `CHECKED_OUT`, `CANCELED`, `COMPLETED`, `EXPIRED` |
| cancellationReason | string | no |  |
| message | string | no |  |
| feePercent | number | no |  |
| feeAmount | number | no |  |
| refundEligible | boolean | no |  |
| refundNote | string | no |  |
| reservation | [MyReservationDetailResponse](#myreservationdetailresponse) | no |  |

### `BookingModificationResultResponse`

| Field | Type | Required | Notes |
| --- | --- | --- | --- |
| bookingReference | string | no |  |
| eligible | boolean | no |  |
| applied | boolean | no |  |
| message | string | no |  |
| previousPrice | [PriceBreakdownResponse](#pricebreakdownresponse) | no |  |
| newPrice | [PriceBreakdownResponse](#pricebreakdownresponse) | no |  |
| reservation | [MyReservationDetailResponse](#myreservationdetailresponse) | no |  |

### `CancelReservationRequest`

| Field | Type | Required | Notes |
| --- | --- | --- | --- |
| reason | string | no |  |

### `CancelServiceRequest`

| Field | Type | Required | Notes |
| --- | --- | --- | --- |
| resolutionNotes | string | no |  |

### `CheckInRequest`

| Field | Type | Required | Notes |
| --- | --- | --- | --- |
| roomId | int | no |  |
| notes | string | no |  |

### `CheckOutRequest`

| Field | Type | Required | Notes |
| --- | --- | --- | --- |
| notes | string | no |  |

### `CleaningTaskResponse`

| Field | Type | Required | Notes |
| --- | --- | --- | --- |
| id | int | no |  |
| roomId | int | no |  |
| roomNumber | string | no |  |
| roomStatus | enum | no | one of: `READY`, `OCCUPIED`, `DIRTY`, `CLEANING`, `MAINTENANCE` |
| taskDescription | string | no |  |
| status | enum | no | one of: `PENDING`, `ASSIGNED`, `IN_PROGRESS`, `COMPLETED`, `CANCELED` |
| assignedToUserId | int | no |  |
| assignedToName | string | no |  |
| createdByUserId | int | no |  |
| startedByUserId | int | no |  |
| completedByUserId | int | no |  |
| assignedAt | date-time | no |  |
| startedAt | date-time | no |  |
| completedAt | date-time | no |  |
| createdAt | date-time | no |  |
| updatedAt | date-time | no |  |

### `CompleteServiceRequest`

| Field | Type | Required | Notes |
| --- | --- | --- | --- |
| resolutionNotes | string | yes |  |

### `ConnectTelegramRequest`

| Field | Type | Required | Notes |
| --- | --- | --- | --- |
| chatId | int | yes |  |

### `CreateCleaningTaskRequest`

| Field | Type | Required | Notes |
| --- | --- | --- | --- |
| roomId | int | yes |  |
| taskDescription | string | no |  |
| assignedToUserId | int | no |  |

### `CreateFacilityRequest`

| Field | Type | Required | Notes |
| --- | --- | --- | --- |
| name | string | yes |  |
| description | string | no |  |
| icon | string | no |  |
| active | boolean | no |  |

### `CreateHotelAdminRequest`

| Field | Type | Required | Notes |
| --- | --- | --- | --- |
| fullName | string | yes |  |
| email | string | yes |  |
| phone | string | yes |  |
| password | string | yes |  |

### `CreatePaymentIntentRequest`

| Field | Type | Required | Notes |
| --- | --- | --- | --- |
| bookingReference | string | yes |  |
| amount | number | yes |  |
| paymentType | enum | yes | one of: `DEPOSIT`, `BALANCE` |
| paymentMethod | enum | no | NL Bank flows only: BANK_TRANSFER or KHQR. Ignored by the simulated flow.; one of: `CASH`, `BANK_TRANSFER`, `SIMULATED_ONLINE`, `KHQR` |
| idempotencyKey | string | yes | Client-generated UUID used to prevent duplicate payment intents. |

### `CreatePaymentRequest`

| Field | Type | Required | Notes |
| --- | --- | --- | --- |
| bookingReference | string | yes |  |
| amount | number | yes |  |
| paymentMethod | enum | yes | CASH or BANK_TRANSFER. KHQR is retained for future integration.; one of: `CASH`, `BANK_TRANSFER`, `SIMULATED_ONLINE`, `KHQR` |
| paymentType | enum | yes | one of: `DEPOSIT`, `BALANCE` |
| transactionReference | string | no |  |
| idempotencyKey | string | yes | Client-generated UUID used to prevent duplicate payment records. |

### `CreateRefundRequest`

| Field | Type | Required | Notes |
| --- | --- | --- | --- |
| bookingReference | string | yes |  |
| paymentId | int | yes |  |
| amount | number | yes |  |
| reason | string | yes |  |
| requestKey | string | yes | Client-generated UUID used to prevent duplicate refund requests. |

### `CreateReservationRequest`

| Field | Type | Required | Notes |
| --- | --- | --- | --- |
| roomTypeId | int | yes |  |
| checkInDate | date | yes |  |
| checkOutDate | date | yes |  |
| adults | int | yes |  |
| children | int | no |  |
| roomQuantity | int | yes |  |
| guest | [ReservationGuestRequest](#reservationguestrequest) | yes |  |
| specialRequests | string | no |  |
| idempotencyKey | string | no |  |

### `CreateReviewRequest`

| Field | Type | Required | Notes |
| --- | --- | --- | --- |
| bookingReference | string | no |  |
| reservationId | int | no |  |
| rating | int | yes |  |
| comment | string | no |  |

### `CreateRoomRequest`

| Field | Type | Required | Notes |
| --- | --- | --- | --- |
| roomTypeId | int | yes |  |
| roomNumber | string | yes |  |
| floorNumber | int | no |  |
| notes | string | no |  |
| active | boolean | no |  |

### `CreateRoomTypeRequest`

| Field | Type | Required | Notes |
| --- | --- | --- | --- |
| name | string | yes |  |
| category | enum | yes | one of: `STANDARD`, `DELUXE`, `SUITE`, `FAMILY` |
| description | string | no |  |
| basePrice | number | yes |  |
| maxOccupancy | int | yes |  |
| bedType | string | no |  |
| roomSize | number | no |  |
| active | boolean | no |  |

### `CreateServiceRequest`

| Field | Type | Required | Notes |
| --- | --- | --- | --- |
| reservationId | int | no |  |
| category | string | yes |  |
| title | string | yes |  |
| description | string | no |  |

### `CreateStaffRequest`

| Field | Type | Required | Notes |
| --- | --- | --- | --- |
| fullName | string | yes |  |
| email | string | yes |  |
| phone | string | yes |  |
| password | string | yes |  |
| role | enum | yes | one of: `CUSTOMER`, `STAFF`, `ADMIN`, `SUPER_ADMIN` |
| staffDuty | enum | no | one of: `FRONT_DESK`, `HOUSEKEEPING` |

### `DashboardSummaryResponse`

| Field | Type | Required | Notes |
| --- | --- | --- | --- |
| date | date | no |  |
| rooms | [RoomSummaryResponse](#roomsummaryresponse) | no |  |
| staff | [StaffSummaryResponse](#staffsummaryresponse) | no |  |
| reservations | [ReservationSummaryResponse](#reservationsummaryresponse) | no |  |
| guestAccounts | int | no |  |
| openServiceRequests | int | no |  |
| openCleaningTasks | int | no |  |

### `DeactivateAccountRequest`

| Field | Type | Required | Notes |
| --- | --- | --- | --- |
| password | string | yes |  |

### `EmailConfigStatusResponse`

| Field | Type | Required | Notes |
| --- | --- | --- | --- |
| enabled | boolean | no |  |
| configured | boolean | no |  |
| provider | string | no |  |

### `FacilityResponse`

| Field | Type | Required | Notes |
| --- | --- | --- | --- |
| id | int | no |  |
| name | string | no |  |
| description | string | no |  |
| icon | string | no |  |
| active | boolean | no |  |
| createdAt | date-time | no |  |

### `FrontDeskCheckInResponse`

| Field | Type | Required | Notes |
| --- | --- | --- | --- |
| reservation | [ReservationDetailResponse](#reservationdetailresponse) | no |  |
| stay | [FrontDeskStayResponse](#frontdeskstayresponse) | no |  |

### `FrontDeskCheckOutResponse`

| Field | Type | Required | Notes |
| --- | --- | --- | --- |
| reservation | [ReservationDetailResponse](#reservationdetailresponse) | no |  |
| stay | [FrontDeskStayResponse](#frontdeskstayresponse) | no |  |
| balance | [ReservationBalanceResponse](#reservationbalanceresponse) | no |  |

### `FrontDeskReservationSummaryResponse`

| Field | Type | Required | Notes |
| --- | --- | --- | --- |
| bookingReference | string | no |  |
| status | enum | no | one of: `PENDING`, `CONFIRMED`, `CHECKED_IN`, `CHECKED_OUT`, `CANCELED`, `COMPLETED`, `EXPIRED` |
| source | enum | no | one of: `WEBSITE`, `FRONT_DESK` |
| roomTypeId | int | no |  |
| roomTypeName | string | no |  |
| checkInDate | date | no |  |
| checkOutDate | date | no |  |
| roomQuantity | int | no |  |
| guestCount | int | no |  |
| primaryGuestName | string | no |  |
| primaryGuestEmail | string | no |  |
| primaryGuestPhone | string | no |  |
| assignedRoomNumber | string | no |  |
| createdAt | date-time | no |  |

### `FrontDeskStayResponse`

| Field | Type | Required | Notes |
| --- | --- | --- | --- |
| stayId | int | no |  |
| bookingReference | string | no |  |
| room | [RoomResponse](#roomresponse) | no |  |
| actualCheckIn | date-time | no |  |
| actualCheckOut | date-time | no |  |
| checkedInById | int | no |  |
| checkedOutById | int | no |  |
| assignedById | int | no |  |
| assignedAt | date-time | no |  |
| notes | string | no |  |

### `HotelImageRequest`

| Field | Type | Required | Notes |
| --- | --- | --- | --- |
| imageUrl | string | yes |  |
| caption | string | no |  |
| displayOrder | int | no |  |
| primary | boolean | no |  |

### `HotelImageResponse`

| Field | Type | Required | Notes |
| --- | --- | --- | --- |
| id | int | no |  |
| imageUrl | string | no |  |
| caption | string | no |  |
| displayOrder | int | no |  |
| primary | boolean | no |  |
| createdAt | date-time | no |  |

### `HotelResponse`

| Field | Type | Required | Notes |
| --- | --- | --- | --- |
| id | int | no |  |
| hotelName | string | no |  |
| description | string | no |  |
| address | string | no |  |
| city | string | no |  |
| country | string | no |  |
| phone | string | no |  |
| email | string | no |  |
| website | string | no |  |
| checkInTime | string | no |  |
| checkOutTime | string | no |  |
| taxRate | number | no |  |
| cancellationPolicy | string | no |  |
| paymentPolicy | string | no |  |
| otherPolicies | string | no |  |
| logoUrl | string | no |  |
| facilities | array[FacilityResponse] | no |  |
| images | array[HotelImageResponse] | no |  |
| createdAt | date-time | no |  |
| updatedAt | date-time | no |  |

### `InventoryReportResponse`

| Field | Type | Required | Notes |
| --- | --- | --- | --- |
| total | int | no |  |
| active | int | no |  |
| inactive | int | no |  |
| byStatus | object | no |  |
| byRoomType | array[RoomTypeInventoryRow] | no |  |

### `MyProfileResponse`

| Field | Type | Required | Notes |
| --- | --- | --- | --- |
| id | int | no |  |
| fullName | string | no |  |
| email | string | no |  |
| phone | string | no |  |
| profileImage | string | no |  |
| role | enum | no | one of: `CUSTOMER`, `STAFF`, `ADMIN`, `SUPER_ADMIN` |
| emailVerified | boolean | no |  |
| active | boolean | no |  |
| createdAt | date-time | no |  |

### `MyReservationDetailResponse`

| Field | Type | Required | Notes |
| --- | --- | --- | --- |
| bookingReference | string | no |  |
| status | enum | no | one of: `PENDING`, `CONFIRMED`, `CHECKED_IN`, `CHECKED_OUT`, `CANCELED`, `COMPLETED`, `EXPIRED` |
| source | enum | no | one of: `WEBSITE`, `FRONT_DESK` |
| roomType | [RoomTypeResponse](#roomtyperesponse) | no |  |
| guest | [ReservationGuestResponse](#reservationguestresponse) | no |  |
| checkInDate | date | no |  |
| checkOutDate | date | no |  |
| adults | int | no |  |
| children | int | no |  |
| guestCount | int | no |  |
| roomQuantity | int | no |  |
| specialRequests | string | no |  |
| roomPreferences | string | no |  |
| price | [PriceBreakdownResponse](#pricebreakdownresponse) | no |  |
| paymentSummary | [ReservationPaymentSummaryResponse](#reservationpaymentsummaryresponse) | no |  |
| pendingExpiresAt | date-time | no |  |
| createdAt | date-time | no |  |
| updatedAt | date-time | no |  |
| timeline | array[ReservationTimelineResponse] | no |  |

### `MyReservationSummaryResponse`

| Field | Type | Required | Notes |
| --- | --- | --- | --- |
| bookingReference | string | no |  |
| status | enum | no | one of: `PENDING`, `CONFIRMED`, `CHECKED_IN`, `CHECKED_OUT`, `CANCELED`, `COMPLETED`, `EXPIRED` |
| roomTypeId | int | no |  |
| roomTypeName | string | no |  |
| checkInDate | date | no |  |
| checkOutDate | date | no |  |
| roomQuantity | int | no |  |
| guestCount | int | no |  |
| totalAmount | number | no |  |
| currency | string | no |  |
| createdAt | date-time | no |  |

### `NLBankCheckoutResponse`

| Field | Type | Required | Notes |
| --- | --- | --- | --- |
| paymentId | int | no |  |
| bookingReference | string | no |  |
| intentId | string | no | NL Bank payment intent id, saved with the order |
| checkoutUrl | string | no | Hosted checkout URL — expires 15 minutes after creation |
| amount | number | no |  |
| currency | string | no |  |
| paymentMethod | enum | no | CASH, BANK_TRANSFER and SIMULATED_ONLINE are active. KHQR payments are processed through the NL Bank workflow.; one of: `CASH`, `BANK_TRANSFER`, `SIMULATED_ONLINE`, `KHQR` |
| paymentStatus | enum | no | Payment status. SUCCESSFUL is the internal PAID state.; one of: `PENDING`, `SUCCESSFUL`, `FAILED`, `CANCELED`, `REVERSED`, `REFUNDED`, `PARTIALLY_REFUNDED` |
| expiresAt | string | no | UTC expiry of the checkout session as reported by NL Bank |
| message | string | no |  |

### `NotificationResponse`

| Field | Type | Required | Notes |
| --- | --- | --- | --- |
| id | int | no |  |
| title | string | no |  |
| message | string | no |  |
| type | enum | no | one of: `RESERVATION`, `PAYMENT`, `CHECK_IN`, `CHECK_OUT`, `SERVICE`, `SYSTEM` |
| relatedEntityType | string | no |  |
| relatedEntityId | int | no |  |
| read | boolean | no |  |
| readAt | date-time | no |  |
| createdAt | date-time | no |  |

### `OccupancyReportResponse`

| Field | Type | Required | Notes |
| --- | --- | --- | --- |
| totalRooms | int | no |  |
| activeRooms | int | no |  |
| occupiedRooms | int | no |  |
| occupancyRate | number | no |  |
| byRoomType | array[RoomTypeOccupancyRow] | no |  |

### `PageResponseAuditLogResponse`

| Field | Type | Required | Notes |
| --- | --- | --- | --- |
| items | array[AuditLogResponse] | no |  |
| page | int | no |  |
| size | int | no |  |
| totalItems | int | no |  |
| totalPages | int | no |  |
| hasNext | boolean | no |  |
| hasPrevious | boolean | no |  |

### `PageResponseCleaningTaskResponse`

| Field | Type | Required | Notes |
| --- | --- | --- | --- |
| items | array[CleaningTaskResponse] | no |  |
| page | int | no |  |
| size | int | no |  |
| totalItems | int | no |  |
| totalPages | int | no |  |
| hasNext | boolean | no |  |
| hasPrevious | boolean | no |  |

### `PageResponseFrontDeskReservationSummaryResponse`

| Field | Type | Required | Notes |
| --- | --- | --- | --- |
| items | array[FrontDeskReservationSummaryResponse] | no |  |
| page | int | no |  |
| size | int | no |  |
| totalItems | int | no |  |
| totalPages | int | no |  |
| hasNext | boolean | no |  |
| hasPrevious | boolean | no |  |

### `PageResponseMyReservationSummaryResponse`

| Field | Type | Required | Notes |
| --- | --- | --- | --- |
| items | array[MyReservationSummaryResponse] | no |  |
| page | int | no |  |
| size | int | no |  |
| totalItems | int | no |  |
| totalPages | int | no |  |
| hasNext | boolean | no |  |
| hasPrevious | boolean | no |  |

### `PageResponseNotificationResponse`

| Field | Type | Required | Notes |
| --- | --- | --- | --- |
| items | array[NotificationResponse] | no |  |
| page | int | no |  |
| size | int | no |  |
| totalItems | int | no |  |
| totalPages | int | no |  |
| hasNext | boolean | no |  |
| hasPrevious | boolean | no |  |

### `PageResponsePaymentResponse`

| Field | Type | Required | Notes |
| --- | --- | --- | --- |
| items | array[PaymentResponse] | no |  |
| page | int | no |  |
| size | int | no |  |
| totalItems | int | no |  |
| totalPages | int | no |  |
| hasNext | boolean | no |  |
| hasPrevious | boolean | no |  |

### `PageResponsePublicReviewResponse`

| Field | Type | Required | Notes |
| --- | --- | --- | --- |
| items | array[PublicReviewResponse] | no |  |
| page | int | no |  |
| size | int | no |  |
| totalItems | int | no |  |
| totalPages | int | no |  |
| hasNext | boolean | no |  |
| hasPrevious | boolean | no |  |

### `PageResponseRefundResponse`

| Field | Type | Required | Notes |
| --- | --- | --- | --- |
| items | array[RefundResponse] | no |  |
| page | int | no |  |
| size | int | no |  |
| totalItems | int | no |  |
| totalPages | int | no |  |
| hasNext | boolean | no |  |
| hasPrevious | boolean | no |  |

### `PageResponseReviewResponse`

| Field | Type | Required | Notes |
| --- | --- | --- | --- |
| items | array[ReviewResponse] | no |  |
| page | int | no |  |
| size | int | no |  |
| totalItems | int | no |  |
| totalPages | int | no |  |
| hasNext | boolean | no |  |
| hasPrevious | boolean | no |  |

### `PageResponseRoomResponse`

| Field | Type | Required | Notes |
| --- | --- | --- | --- |
| items | array[RoomResponse] | no |  |
| page | int | no |  |
| size | int | no |  |
| totalItems | int | no |  |
| totalPages | int | no |  |
| hasNext | boolean | no |  |
| hasPrevious | boolean | no |  |

### `PageResponseRoomToCleanResponse`

| Field | Type | Required | Notes |
| --- | --- | --- | --- |
| items | array[RoomToCleanResponse] | no |  |
| page | int | no |  |
| size | int | no |  |
| totalItems | int | no |  |
| totalPages | int | no |  |
| hasNext | boolean | no |  |
| hasPrevious | boolean | no |  |

### `PageResponseRoomTypeResponse`

| Field | Type | Required | Notes |
| --- | --- | --- | --- |
| items | array[RoomTypeResponse] | no |  |
| page | int | no |  |
| size | int | no |  |
| totalItems | int | no |  |
| totalPages | int | no |  |
| hasNext | boolean | no |  |
| hasPrevious | boolean | no |  |

### `PageResponseServiceRequestResponse`

| Field | Type | Required | Notes |
| --- | --- | --- | --- |
| items | array[ServiceRequestResponse] | no |  |
| page | int | no |  |
| size | int | no |  |
| totalItems | int | no |  |
| totalPages | int | no |  |
| hasNext | boolean | no |  |
| hasPrevious | boolean | no |  |

### `PageResponseUserResponse`

| Field | Type | Required | Notes |
| --- | --- | --- | --- |
| items | array[UserResponse] | no |  |
| page | int | no |  |
| size | int | no |  |
| totalItems | int | no |  |
| totalPages | int | no |  |
| hasNext | boolean | no |  |
| hasPrevious | boolean | no |  |

### `PaymentConfigStatusResponse`

| Field | Type | Required | Notes |
| --- | --- | --- | --- |
| maxPaymentAmount | number | no |  |
| simulationMode | string | no |  |
| simulationDelayMs | int | no |  |
| receiptPrefix | string | no |  |
| refundReferencePrefix | string | no |  |
| simulationReferencePrefix | string | no |  |
| nlbankEnabled | boolean | no |  |

### `PaymentIntentResponse`

| Field | Type | Required | Notes |
| --- | --- | --- | --- |
| paymentId | int | no |  |
| bookingReference | string | no |  |
| amount | number | no |  |
| currency | string | no |  |
| paymentType | enum | no | one of: `DEPOSIT`, `BALANCE` |
| paymentMethod | enum | no | Payment method. KHQR is retained for future Bakong integration.; one of: `CASH`, `BANK_TRANSFER`, `SIMULATED_ONLINE`, `KHQR` |
| paymentStatus | enum | no | SUCCESSFUL is the internal PAID state.; one of: `PENDING`, `SUCCESSFUL`, `FAILED`, `CANCELED`, `REVERSED`, `REFUNDED`, `PARTIALLY_REFUNDED` |
| simulationReference | string | no |  |
| simulated | boolean | no |  |
| message | string | no |  |
| createdAt | date-time | no |  |

### `PaymentReportResponse`

| Field | Type | Required | Notes |
| --- | --- | --- | --- |
| from | date-time | no |  |
| to | date-time | no |  |
| total | int | no |  |
| totalAmount | number | no |  |
| byStatus | object | no |  |
| byMethod | object | no |  |

### `PaymentResponse`

| Field | Type | Required | Notes |
| --- | --- | --- | --- |
| id | int | no |  |
| bookingReference | string | no |  |
| amount | number | no |  |
| currency | string | no |  |
| paymentType | enum | no | one of: `DEPOSIT`, `BALANCE` |
| paymentMethod | enum | no | Payment method. KHQR is retained for future Bakong integration.; one of: `CASH`, `BANK_TRANSFER`, `SIMULATED_ONLINE`, `KHQR` |
| paymentStatus | enum | no | SUCCESSFUL is the internal PAID state.; one of: `PENDING`, `SUCCESSFUL`, `FAILED`, `CANCELED`, `REVERSED`, `REFUNDED`, `PARTIALLY_REFUNDED` |
| transactionReference | string | no |  |
| receiptNumber | string | no |  |
| idempotencyKey | string | no |  |
| simulated | boolean | no |  |
| refundedAmount | number | no |  |
| recordedBy | string | no |  |
| verifiedBy | string | no |  |
| paidAt | date-time | no |  |
| createdAt | date-time | no |  |

### `PriceBreakdownResponse`

| Field | Type | Required | Notes |
| --- | --- | --- | --- |
| nights | int | no |  |
| rooms | int | no |  |
| nightlyRate | number | no |  |
| subtotal | number | no |  |
| additionalFees | number | no |  |
| discountAmount | number | no |  |
| taxRate | number | no |  |
| taxAmount | number | no |  |
| totalAmount | number | no |  |
| currency | string | no |  |

### `PublicHotelResponse`

| Field | Type | Required | Notes |
| --- | --- | --- | --- |
| hotelName | string | no |  |
| description | string | no |  |
| address | string | no |  |
| city | string | no |  |
| country | string | no |  |
| phone | string | no |  |
| email | string | no |  |
| website | string | no |  |
| checkInTime | string | no |  |
| checkOutTime | string | no |  |
| cancellationPolicy | string | no |  |
| paymentPolicy | string | no |  |
| otherPolicies | string | no |  |
| logoUrl | string | no |  |
| facilities | array[FacilityResponse] | no |  |
| images | array[HotelImageResponse] | no |  |

### `PublicReviewResponse`

| Field | Type | Required | Notes |
| --- | --- | --- | --- |
| id | int | no |  |
| customerName | string | no |  |
| roomTypeName | string | no |  |
| rating | int | no |  |
| comment | string | no |  |
| createdAt | date-time | no |  |

### `ReceiptResponse`

| Field | Type | Required | Notes |
| --- | --- | --- | --- |
| receiptNumber | string | no |  |
| hotelName | string | no |  |
| hotelAddress | string | no |  |
| hotelCity | string | no |  |
| hotelCountry | string | no |  |
| hotelPhone | string | no |  |
| hotelEmail | string | no |  |
| bookingReference | string | no |  |
| amount | number | no |  |
| currency | string | no |  |
| paymentMethod | enum | no | Payment method. KHQR is retained for future Bakong integration.; one of: `CASH`, `BANK_TRANSFER`, `SIMULATED_ONLINE`, `KHQR` |
| transactionReference | string | no |  |
| paymentStatus | enum | no | SUCCESSFUL is the internal PAID state.; one of: `PENDING`, `SUCCESSFUL`, `FAILED`, `CANCELED`, `REVERSED`, `REFUNDED`, `PARTIALLY_REFUNDED` |
| transactionDate | date-time | no |  |
| generatedAt | date-time | no |  |
| simulated | boolean | no |  |

### `RefundDecisionRequest`

| Field | Type | Required | Notes |
| --- | --- | --- | --- |
| reason | string | no |  |
| refundReference | string | no |  |

### `RefundReportResponse`

| Field | Type | Required | Notes |
| --- | --- | --- | --- |
| from | date-time | no |  |
| to | date-time | no |  |
| total | int | no |  |
| totalAmount | number | no |  |
| byStatus | object | no |  |

### `RefundResponse`

| Field | Type | Required | Notes |
| --- | --- | --- | --- |
| id | int | no |  |
| refundReference | string | no |  |
| bookingReference | string | no |  |
| paymentId | int | no |  |
| amount | number | no |  |
| currency | string | no |  |
| reason | string | no |  |
| refundStatus | enum | no | one of: `PENDING`, `APPROVED`, `REJECTED`, `PROCESSED`, `FAILED` |
| requestedBy | string | no |  |
| reviewedBy | string | no |  |
| reviewedAt | date-time | no |  |
| completedAt | date-time | no |  |
| createdAt | date-time | no |  |

### `ReservationBalanceResponse`

| Field | Type | Required | Notes |
| --- | --- | --- | --- |
| bookingReference | string | no |  |
| totalAmount | number | no |  |
| currency | string | no |  |
| paidAmount | number | no |  |
| refundedAmount | number | no |  |
| netPaidAmount | number | no |  |
| outstandingBalance | number | no |  |
| fullyPaid | boolean | no |  |

### `ReservationDetailResponse`

| Field | Type | Required | Notes |
| --- | --- | --- | --- |
| bookingReference | string | no |  |
| status | enum | no | one of: `PENDING`, `CONFIRMED`, `CHECKED_IN`, `CHECKED_OUT`, `CANCELED`, `COMPLETED`, `EXPIRED` |
| source | enum | no | one of: `WEBSITE`, `FRONT_DESK` |
| customerId | int | no |  |
| roomType | [RoomTypeResponse](#roomtyperesponse) | no |  |
| checkInDate | date | no |  |
| checkOutDate | date | no |  |
| adults | int | no |  |
| children | int | no |  |
| guestCount | int | no |  |
| roomQuantity | int | no |  |
| guest | [ReservationGuestResponse](#reservationguestresponse) | no |  |
| specialRequests | string | no |  |
| roomPreferences | string | no |  |
| price | [PriceBreakdownResponse](#pricebreakdownresponse) | no |  |
| pendingExpiresAt | date-time | no |  |
| createdAt | date-time | no |  |
| updatedAt | date-time | no |  |
| timeline | array[ReservationTimelineResponse] | no |  |

### `ReservationGuestRequest`

| Field | Type | Required | Notes |
| --- | --- | --- | --- |
| fullName | string | yes |  |
| email | string | yes |  |
| phone | string | yes |  |

### `ReservationGuestResponse`

| Field | Type | Required | Notes |
| --- | --- | --- | --- |
| fullName | string | no |  |
| email | string | no |  |
| phone | string | no |  |

### `ReservationPaymentSummaryResponse`

| Field | Type | Required | Notes |
| --- | --- | --- | --- |
| paymentId | int | no |  |
| status | enum | no | Payment status. SUCCESSFUL is the internal PAID state.; one of: `PENDING`, `SUCCESSFUL`, `FAILED`, `CANCELED`, `REVERSED`, `REFUNDED`, `PARTIALLY_REFUNDED` |
| amount | number | no |  |
| receiptNumber | string | no |  |
| paidAt | date-time | no |  |

### `ReservationQuoteRequest`

| Field | Type | Required | Notes |
| --- | --- | --- | --- |
| roomTypeId | int | yes |  |
| checkInDate | date | yes |  |
| checkOutDate | date | yes |  |
| adults | int | yes |  |
| children | int | no |  |
| roomQuantity | int | yes |  |

### `ReservationQuoteResponse`

| Field | Type | Required | Notes |
| --- | --- | --- | --- |
| roomTypeId | int | no |  |
| checkInDate | date | no |  |
| checkOutDate | date | no |  |
| adults | int | no |  |
| children | int | no |  |
| roomQuantity | int | no |  |
| availableRooms | int | no |  |
| price | [PriceBreakdownResponse](#pricebreakdownresponse) | no |  |

### `ReservationReportResponse`

| Field | Type | Required | Notes |
| --- | --- | --- | --- |
| from | date-time | no |  |
| to | date-time | no |  |
| total | int | no |  |
| byStatus | object | no |  |

### `ReservationResponse`

| Field | Type | Required | Notes |
| --- | --- | --- | --- |
| bookingReference | string | no |  |
| status | enum | no | one of: `PENDING`, `CONFIRMED`, `CHECKED_IN`, `CHECKED_OUT`, `CANCELED`, `COMPLETED`, `EXPIRED` |
| roomTypeId | int | no |  |
| checkInDate | date | no |  |
| checkOutDate | date | no |  |
| guestCount | int | no |  |
| roomQuantity | int | no |  |
| totalAmount | number | no |  |
| currency | string | no |  |
| createdAt | date-time | no |  |

### `ReservationSummaryResponse`

| Field | Type | Required | Notes |
| --- | --- | --- | --- |
| byStatus | object | no |  |
| todayArrivals | int | no |  |
| todayDepartures | int | no |  |
| activeStays | int | no |  |

### `ReservationTimelineResponse`

| Field | Type | Required | Notes |
| --- | --- | --- | --- |
| status | enum | no | one of: `PENDING`, `CONFIRMED`, `CHECKED_IN`, `CHECKED_OUT`, `CANCELED`, `COMPLETED`, `EXPIRED` |
| changedAt | date-time | no |  |
| changedBy | string | no |  |
| reason | string | no |  |

### `RevenueReportResponse`

| Field | Type | Required | Notes |
| --- | --- | --- | --- |
| from | date-time | no |  |
| to | date-time | no |  |
| grossCollected | number | no |  |
| processedRefunds | number | no |  |
| netRevenue | number | no |  |
| paymentCount | int | no |  |
| refundCount | int | no |  |
| byMethod | object | no |  |

### `ReviewResponse`

| Field | Type | Required | Notes |
| --- | --- | --- | --- |
| id | int | no |  |
| reservationId | int | no |  |
| bookingReference | string | no |  |
| rating | int | no |  |
| comment | string | no |  |
| status | enum | no | one of: `PENDING`, `PUBLISHED`, `HIDDEN` |
| createdAt | date-time | no |  |

### `RoomDetailResponse`

| Field | Type | Required | Notes |
| --- | --- | --- | --- |
| id | int | no |  |
| roomTypeId | int | no |  |
| roomTypeName | string | no |  |
| roomNumber | string | no |  |
| floorNumber | int | no |  |
| status | enum | no | one of: `READY`, `OCCUPIED`, `DIRTY`, `CLEANING`, `MAINTENANCE` |
| active | boolean | no |  |
| notes | string | no |  |
| createdAt | date-time | no |  |
| updatedAt | date-time | no |  |

### `RoomFacilityResponse`

| Field | Type | Required | Notes |
| --- | --- | --- | --- |
| id | int | no |  |
| name | string | no |  |
| icon | string | no |  |

### `RoomResponse`

| Field | Type | Required | Notes |
| --- | --- | --- | --- |
| id | int | no |  |
| roomTypeId | int | no |  |
| roomTypeName | string | no |  |
| roomNumber | string | no |  |
| floorNumber | int | no |  |
| status | enum | no | one of: `READY`, `OCCUPIED`, `DIRTY`, `CLEANING`, `MAINTENANCE` |
| active | boolean | no |  |
| notes | string | no |  |
| createdAt | date-time | no |  |
| updatedAt | date-time | no |  |

### `RoomSummaryResponse`

| Field | Type | Required | Notes |
| --- | --- | --- | --- |
| total | int | no |  |
| active | int | no |  |
| inactive | int | no |  |
| byStatus | object | no |  |

### `RoomToCleanResponse`

| Field | Type | Required | Notes |
| --- | --- | --- | --- |
| roomId | int | no |  |
| roomNumber | string | no |  |
| roomTypeId | int | no |  |
| roomTypeName | string | no |  |
| roomStatus | enum | no | one of: `READY`, `OCCUPIED`, `DIRTY`, `CLEANING`, `MAINTENANCE` |
| openTaskId | int | no |  |
| openTaskStatus | enum | no | one of: `PENDING`, `ASSIGNED`, `IN_PROGRESS`, `COMPLETED`, `CANCELED` |
| assignedToUserId | int | no |  |
| assignedToName | string | no |  |

### `RoomTypeImageRequest`

| Field | Type | Required | Notes |
| --- | --- | --- | --- |
| imageUrl | string | yes |  |
| caption | string | no |  |
| displayOrder | int | no |  |
| primary | boolean | no |  |

### `RoomTypeImageResponse`

| Field | Type | Required | Notes |
| --- | --- | --- | --- |
| id | int | no |  |
| imageUrl | string | no |  |
| caption | string | no |  |
| displayOrder | int | no |  |
| primary | boolean | no |  |
| createdAt | date-time | no |  |

### `RoomTypeInventoryRow`

| Field | Type | Required | Notes |
| --- | --- | --- | --- |
| roomTypeName | string | no |  |
| total | int | no |  |
| active | int | no |  |
| inactive | int | no |  |
| occupied | int | no |  |

### `RoomTypeOccupancyRow`

| Field | Type | Required | Notes |
| --- | --- | --- | --- |
| roomTypeName | string | no |  |
| total | int | no |  |
| occupied | int | no |  |
| occupancyRate | number | no |  |

### `RoomTypeResponse`

| Field | Type | Required | Notes |
| --- | --- | --- | --- |
| id | int | no |  |
| name | string | no |  |
| category | enum | no | one of: `STANDARD`, `DELUXE`, `SUITE`, `FAMILY` |
| description | string | no |  |
| basePrice | number | no |  |
| maxOccupancy | int | no |  |
| bedType | string | no |  |
| roomSize | number | no |  |
| active | boolean | no |  |
| facilities | array[RoomFacilityResponse] | no |  |
| images | array[RoomTypeImageResponse] | no |  |
| createdAt | date-time | no |  |
| updatedAt | date-time | no |  |

### `ServiceRequestResponse`

| Field | Type | Required | Notes |
| --- | --- | --- | --- |
| id | int | no |  |
| reservationId | int | no |  |
| bookingReference | string | no |  |
| category | string | no |  |
| title | string | no |  |
| description | string | no |  |
| status | enum | no | one of: `REQUESTED`, `ACKNOWLEDGED`, `IN_PROGRESS`, `COMPLETED`, `CANCELED` |
| assignedToUserId | int | no |  |
| assignedToName | string | no |  |
| resolutionNotes | string | no |  |
| createdAt | date-time | no |  |
| updatedAt | date-time | no |  |
| resolvedAt | date-time | no |  |

### `SettlementRequest`

| Field | Type | Required | Notes |
| --- | --- | --- | --- |
| simulationReference | string | yes |  |

### `SseEmitter`

| Field | Type | Required | Notes |
| --- | --- | --- | --- |
| timeout | int | no |  |

### `StaffSummaryResponse`

| Field | Type | Required | Notes |
| --- | --- | --- | --- |
| total | int | no |  |
| active | int | no |  |
| inactive | int | no |  |
| byRole | object | no |  |
| byDuty | object | no |  |

### `SystemSettingResponse`

| Field | Type | Required | Notes |
| --- | --- | --- | --- |
| settingKey | string | no |  |
| settingValue | object | no |  |
| category | string | no |  |
| description | string | no |  |
| updatedAt | date-time | no |  |
| public | boolean | no |  |

### `SystemSettingsResponse`

| Field | Type | Required | Notes |
| --- | --- | --- | --- |
| settings | array[SystemSettingResponse] | no |  |
| email | [EmailConfigStatusResponse](#emailconfigstatusresponse) | no |  |
| payment | [PaymentConfigStatusResponse](#paymentconfigstatusresponse) | no |  |

### `TelegramStatusResponse`

| Field | Type | Required | Notes |
| --- | --- | --- | --- |
| connected | boolean | no |  |
| chatId | int | no |  |
| notificationsEnabled | boolean | no |  |
| connectedAt | date-time | no |  |

### `UnreadNotificationCountResponse`

| Field | Type | Required | Notes |
| --- | --- | --- | --- |
| unreadCount | int | no |  |

### `UpdateFacilityActiveRequest`

| Field | Type | Required | Notes |
| --- | --- | --- | --- |
| active | boolean | yes |  |

### `UpdateFacilityRequest`

| Field | Type | Required | Notes |
| --- | --- | --- | --- |
| name | string | yes |  |
| description | string | no |  |
| icon | string | no |  |

### `UpdateHotelAdminRequest`

| Field | Type | Required | Notes |
| --- | --- | --- | --- |
| fullName | string | no |  |
| phone | string | no |  |

### `UpdateHotelFacilitiesRequest`

| Field | Type | Required | Notes |
| --- | --- | --- | --- |
| facilityIds | array[int] | yes |  |

### `UpdateHotelRequest`

| Field | Type | Required | Notes |
| --- | --- | --- | --- |
| hotelName | string | yes |  |
| description | string | no |  |
| address | string | no |  |
| city | string | no |  |
| country | string | no |  |
| phone | string | no |  |
| email | string | no |  |
| website | string | no |  |
| checkInTime | string | no |  |
| checkOutTime | string | no |  |
| taxRate | number | no |  |
| cancellationPolicy | string | no |  |
| paymentPolicy | string | no |  |
| otherPolicies | string | no |  |
| logoUrl | string | no |  |

### `UpdatePaymentStatusRequest`

| Field | Type | Required | Notes |
| --- | --- | --- | --- |
| status | enum | yes | Payment status. SUCCESSFUL is the internal PAID state.; one of: `PENDING`, `SUCCESSFUL`, `FAILED`, `CANCELED`, `REVERSED`, `REFUNDED`, `PARTIALLY_REFUNDED` |
| reason | string | no |  |

### `UpdateProfileRequest`

| Field | Type | Required | Notes |
| --- | --- | --- | --- |
| fullName | string | yes |  |
| phone | string | yes |  |
| profileImage | string | no |  |

### `UpdateReservationRequest`

| Field | Type | Required | Notes |
| --- | --- | --- | --- |
| checkInDate | date | yes |  |
| checkOutDate | date | yes |  |
| adults | int | yes |  |
| children | int | yes |  |
| roomQuantity | int | yes |  |
| roomTypeId | int | no |  |
| specialRequests | string | no |  |
| reason | string | no |  |
| guest | [ReservationGuestRequest](#reservationguestrequest) | no |  |

### `UpdateRoomActiveRequest`

| Field | Type | Required | Notes |
| --- | --- | --- | --- |
| active | boolean | yes |  |

### `UpdateRoomRequest`

| Field | Type | Required | Notes |
| --- | --- | --- | --- |
| roomNumber | string | yes |  |
| floorNumber | int | no |  |
| notes | string | no |  |

### `UpdateRoomStatusRequest`

| Field | Type | Required | Notes |
| --- | --- | --- | --- |
| status | enum | yes | one of: `READY`, `OCCUPIED`, `DIRTY`, `CLEANING`, `MAINTENANCE` |
| reason | string | no |  |

### `UpdateRoomTypeActiveRequest`

| Field | Type | Required | Notes |
| --- | --- | --- | --- |
| active | boolean | yes |  |

### `UpdateRoomTypeAssignmentRequest`

| Field | Type | Required | Notes |
| --- | --- | --- | --- |
| roomTypeId | int | yes |  |

### `UpdateRoomTypeFacilitiesRequest`

| Field | Type | Required | Notes |
| --- | --- | --- | --- |
| facilityIds | array[int] | yes |  |

### `UpdateRoomTypeRequest`

| Field | Type | Required | Notes |
| --- | --- | --- | --- |
| name | string | yes |  |
| category | enum | yes | one of: `STANDARD`, `DELUXE`, `SUITE`, `FAMILY` |
| description | string | no |  |
| basePrice | number | yes |  |
| maxOccupancy | int | yes |  |
| bedType | string | no |  |
| roomSize | number | no |  |

### `UpdateStaffActiveRequest`

| Field | Type | Required | Notes |
| --- | --- | --- | --- |
| active | boolean | yes |  |

### `UpdateStaffRequest`

| Field | Type | Required | Notes |
| --- | --- | --- | --- |
| fullName | string | no |  |
| phone | string | no |  |
| staffDuty | enum | no | one of: `FRONT_DESK`, `HOUSEKEEPING` |

### `UpdateSystemSettingRequest`

| Field | Type | Required | Notes |
| --- | --- | --- | --- |
| settingValue | object | yes |  |

### `UserResponse`

| Field | Type | Required | Notes |
| --- | --- | --- | --- |
| id | int | no |  |
| fullName | string | no |  |
| email | string | no |  |
| phone | string | no |  |
| role | enum | no | one of: `CUSTOMER`, `STAFF`, `ADMIN`, `SUPER_ADMIN` |
| staffDuty | enum | no | one of: `FRONT_DESK`, `HOUSEKEEPING` |
| emailVerified | boolean | no |  |
| active | boolean | no |  |

