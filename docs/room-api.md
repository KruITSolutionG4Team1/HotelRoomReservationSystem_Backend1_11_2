# Room Management API

Base URL: `/api/v1` · Auth: `Authorization: Bearer <accessToken>` on every endpoint below.

Audience: Yong (room management UI), Rith (customer room display / availability), plus BE-05 / BE-08 / BE-10 integrators.

---

## 1. Conventions

### Response envelope
Every response uses `ApiResponse`:

```json
{
  "success": true,
  "message": "Success",
  "data": { },
  "timestamp": "2026-12-13T10:15:30Z"
}
```

On error, `success=false`, `data` is omitted, `errors` and `path` are included:

```json
{
  "success": false,
  "message": "Validation failed",
  "errors": { "name": "Room type name is required" },
  "timestamp": "2026-12-13T10:15:30Z",
  "path": "/api/v1/room-types"
}
```

### Pagination
Paginated endpoints return `PageResponse` in `data`:

```json
{
  "items": [ ],
  "page": 0,
  "size": 20,
  "totalItems": 3,
  "totalPages": 1,
  "hasNext": false,
  "hasPrevious": false
}
```

Query params: `page` (≥0, default 0), `size` (1–100, default 20), `sortBy` (default `id`), `sortDir` (`asc`/`desc`, default `desc`).

### Date/times
ISO-8601 local date-times, UTC.

---

## 2. Roles & permissions

| Group | Required |
|---|---|
| `GET` room types / facilities / inventory | any authenticated user |
| Room type writes (create/update/active/facilities/images) | `ADMIN`, `SUPER_ADMIN` |
| Physical room create/update/assign-type/active | `ADMIN`, `SUPER_ADMIN` |
| Physical room reads & status history | `ADMIN`, `SUPER_ADMIN`, `STAFF` |
| Room status update | `ADMIN`, `SUPER_ADMIN`, or `STAFF` with duty rules (§6) |
| Facility writes (create/update/active) | `ADMIN`, `SUPER_ADMIN` |

Staff duties: `FRONT_DESK`, `HOUSEKEEPING` (from `StaffDuty`).

### Enums
- `RoomStatus`: `READY`, `OCCUPIED`, `DIRTY`, `CLEANING`, `MAINTENANCE`
- `RoomTypeCategory`: `STANDARD`, `DELUXE`, `SUITE`, `FAMILY`

---

## 3. Room types

`RoomType` fields returned: `id, name, category, description, basePrice, maxOccupancy, bedType, roomSize, active, facilities[], images[], createdAt, updatedAt`.

```json
{
  "id": 1,
  "name": "Deluxe King",
  "category": "DELUXE",
  "description": "Spacious room with king bed",
  "basePrice": 150.00,
  "maxOccupancy": 2,
  "bedType": "King",
  "roomSize": 32.5,
  "active": true,
  "facilities": [{ "id": 1, "name": "WiFi", "icon": "wifi" }],
  "images": [{ "id": 1, "imageUrl": "https://cdn/room1.jpg", "caption": "Main", "displayOrder": 0, "primary": true, "createdAt": "2026-12-13T10:00:00" }],
  "createdAt": "2026-12-13T10:00:00",
  "updatedAt": "2026-12-13T10:10:00"
}
```

### `POST /room-types` — Admin
```json
{
  "name": "Deluxe King",
  "category": "DELUXE",
  "description": "Spacious room with king bed",
  "basePrice": 150.00,
  "maxOccupancy": 2,
  "bedType": "King",
  "roomSize": 32.5,
  "active": true
}
```
- `name` required, ≤100, unique (case-insensitive) → `409`.
- `basePrice` required, ≥0, up to 10 integer/2 decimal digits.
- `maxOccupancy` required, 1–50.
- `roomSize` optional, >0 when provided.
- Returns `201` + created room type.

### `GET /room-types`
Query: `active` (bool), `category`, `keyword` (matches name/description), + pagination.

### `GET /room-types/{id}` → room type detail.

### `PUT /room-types/{id}` — Admin
Same body as create except no `active` (use the active endpoint). Full replace of editable fields.

### `PATCH /room-types/{id}/active` — Admin
```json
{ "active": false }
```
- Deactivation returns `409` if the type still has **active physical rooms**; deactivate its rooms first.

### `PUT /room-types/{id}/facilities` — Admin
Replaces the whole facility set.
```json
{ "facilityIds": [1, 2, 3] }
```
- `404` if any facility id is missing; `400` if any is inactive. Duplicates are ignored.

### Images
| Method | Path | Body |
|---|---|---|
| `POST` | `/room-types/{id}/images` (Admin) | `{"imageUrl":"https://...","caption":"Main","displayOrder":0,"primary":true}` |
| `PATCH` | `/room-types/{id}/images/{imageId}` (Admin) | same as create |
| `DELETE` | `/room-types/{id}/images/{imageId}` (Admin) | — |

Only one image is primary per room type (setting one clears the rest). `imageUrl` required ≤500.

---

## 4. Facilities & amenities catalog

Facility fields: `id, name, description, icon, active, createdAt`.

| Method | Path | Notes |
|---|---|---|
| `GET` | `/facilities` | Query `active` (bool), `keyword` (name/description). Any authenticated user. |
| `GET` | `/facilities/{id}` | Any authenticated user. |
| `POST` | `/facilities` (Admin) | `{"name":"WiFi","description":"High speed","icon":"wifi"}`; name required/unique → `409`. |
| `PUT` | `/facilities/{id}` (Admin) | `{"name":"WiFi","description":"...","icon":"wifi"}` |
| `PATCH` | `/facilities/{id}/active` (Admin) | `{"active":false}` |

Facilities are a shared catalog; room types reference them via `/room-types/{id}/facilities`.

---

## 5. Physical rooms

> Customers book room **types**; staff assign physical rooms at check-in.

Room fields: `id, roomTypeId, roomTypeName, roomNumber, floorNumber, status, active, notes, createdAt, updatedAt`.

### `POST /rooms` — Admin
```json
{ "roomTypeId": 1, "roomNumber": "101", "floorNumber": 1, "notes": "Near elevator", "active": true }
```
- `roomNumber` required ≤30, **unique case-insensitive** → `409`.
- `roomTypeId` must exist and be active → `400` if inactive, `404` if missing.
- New rooms start as `READY`.

### `GET /rooms`
Query: `roomNumber` (partial), `roomTypeId`, `status`, `active`, `floorNumber`, + pagination.

### `GET /rooms/{id}` → room detail.

### `PUT /rooms/{id}` — Admin
```json
{ "roomNumber": "101", "floorNumber": 1, "notes": "Near elevator" }
```
To change the room type use the dedicated endpoint.

### `PATCH /rooms/{id}/room-type` — Admin
```json
{ "roomTypeId": 2 }
```
Room type must exist and be active.

### `PATCH /rooms/{id}/active` — Admin
```json
{ "active": false }
```
- Returns `409` if the room is currently `OCCUPIED` (check out / change status first).

### `PATCH /rooms/{id}/status`
```json
{ "status": "CLEANING", "reason": "Guest checked out" }
```
See §6 for allowed transitions and duty rules.

### `GET /rooms/{id}/status-history`
```json
[
  {
    "id": 10,
    "roomId": 1,
    "previousStatus": "READY",
    "newStatus": "OCCUPIED",
    "changedById": 5,
    "changedByName": "Front Desk Agent",
    "reason": "Check-in",
    "createdAt": "2026-12-13T14:02:00"
  }
]
```
Newest first.

---

## 6. Room status model

### State machine
| From | Allowed to |
|---|---|
| `READY` | `OCCUPIED`, `DIRTY`, `CLEANING`, `MAINTENANCE` |
| `OCCUPIED` | `DIRTY`, `CLEANING`, `MAINTENANCE` |
| `DIRTY` | `CLEANING`, `MAINTENANCE`, `READY` |
| `CLEANING` | `READY`, `DIRTY`, `MAINTENANCE` |
| `MAINTENANCE` | `READY`, `DIRTY`, `CLEANING` |

`OCCUPIED` may only be entered from `READY` (check-in rule).

### Duty permissions (STAFF)
| Duty | May set |
|---|---|
| `FRONT_DESK` | `OCCUPIED`, `DIRTY`, `MAINTENANCE` |
| `HOUSEKEEPING` | `DIRTY`, `CLEANING`, `READY`, `MAINTENANCE` |
| `ADMIN` / `SUPER_ADMIN` | any valid transition |

A change must satisfy **both** the state machine and the duty rule.

### Status errors
- Same status → `409`.
- Invalid transition → `409`.
- STAFF duty not permitted → `403`.
- Inactive room (`active=false`) → `409`.
- Invalid `status` enum value → `400`.

---

## 7. Room inventory

### `GET /room-inventory`
Query: `roomTypeId` (optional), `status` (optional `RoomStatus`).

### `GET /room-inventory/{roomTypeId}`
Shortcut for a single type.

```json
{
  "success": true,
  "message": "Success",
  "data": [
    {
      "roomTypeId": 1,
      "roomTypeName": "Deluxe King",
      "roomTypeActive": true,
      "totalRooms": 10,
      "activeRooms": 9,
      "inactiveRooms": 1,
      "bookableRooms": 9,
      "readyRooms": 4,
      "occupiedRooms": 3,
      "dirtyRooms": 0,
      "cleaningRooms": 2,
      "maintenanceRooms": 0
    }
  ]
}
```

Field semantics:
- `totalRooms` — all physical rooms of the type (active + inactive).
- `activeRooms` / `inactiveRooms` — split by room active flag.
- `bookableRooms` — **active** rooms, and `0` when the room type itself is inactive. Deactivated rooms are never bookable.
- Per-status counts (`readyRooms`, …) count **active** rooms only.
- `bookableRooms` / per-status counts reflect *current* state only. **Date-overlap availability is BE-05's responsibility** and is not computed here.

Filtering behavior:
- `status=<X>` returns only room types that currently have at least one **active** room in that status.
- Totals and the full per-status breakdown are always computed over **all** rooms of the type, regardless of the status filter.
- Without `roomTypeId`, the summary excludes inactive room types. Requesting a specific inactive type by id still returns its detail (with `bookableRooms=0`).

---

## 8. Error codes

| Code | When |
|---|---|
| `400` | Bean validation failure, invalid enum, inactive type/facility assignment, inactive room status change |
| `401` | Missing/invalid/expired access token |
| `403` | Authenticated but role/duty not allowed |
| `404` | Entity not found (room, room type, facility, image) |
| `409` | Duplicate name/room number, invalid status transition, same status, deactivation guard |
| `429` | Rate limited (auth endpoints) |
| `500` | Unexpected error |

---

## 9. Deletion & visibility policy

- No hard-delete endpoints: room types, rooms, and facilities are **deactivated**, not deleted (the spec's approved "deactivation approach").
- Referential safety is enforced: a type with active rooms, or an occupied room, cannot be deactivated (`409`).
- All endpoints require an access token; there is no anonymous/public read — customer listing is served to authenticated users.

---

## 10. Integration notes

- **BE-05** — availability search uses `bookableRooms` + per-status counts; date-range overlap is computed by BE-05, not here.
- **BE-08** — physical room assignment must respect that a room can only be occupied from `READY`.
- **BE-10** — housekeeping status updates are limited to the `HOUSEKEEPING` duty set in §6.
- Contract owners: **Yong** (management UI), **Rith** (customer display/availability).
