# Issue #11 — Customer Workflow & API Testing Report

Scope: full customer journey (17 steps), API integration, validation, error handling, and database consistency (issue #11 §1–§7).

---

## 1. Environments

| Layer | Environment |
|---|---|
| Automated suite | Java 21 · Maven (`./mvnw -o test`) · H2 (PostgreSQL mode) by default · Testcontainers PostgreSQL 17 for 8 workflow/security suites |
| Live API audit | App on `localhost:8080` against local PostgreSQL (`stayzen`), script `tools/audit/issue11_journey_audit.py` |

Test-container suites (real PostgreSQL): `AccessControlMatrixIntegrationTest`, `DashboardIntegrationTest`, `DatabaseMigrationTest`, `FrontDeskWorkflowIntegrationTest`, `HousekeepingTaskIntegrationTest`, `ReservationRulesIntegrationTest`, `RoomCleaningStatusIntegrationTest`, `StaffManagementIntegrationTest`.

---

## 2. §6 Automated test coverage report

**Result: 342 tests, 50 test classes, 0 failures, 0 errors (run: `./mvnw -o test`).**

### By layer

| Layer | Tests | Notes |
|---|---|---|
| `service.*` | 185 | Business rules, workflows, Testcontainers integration suites |
| `controller.*` | 143 | HTTP contracts, auth matrix, validation, error envelopes |
| `enums.*` + app/migration | 14 | Lifecycle/state-flow guards, Flyway migration sanity |
| **Total** | **342** | |

### Customer-workflow-focused suites

| Suite | Tests | Covers |
|---|---|---|
| `SecurityIntegrationTest` | 25 | Authentication, token, role/duty authorization |
| `ReservationServiceImplTest` | 22 | Reservation create/assign/check-in/check-out rules (unit, mocked repos) |
| `FrontDeskWorkflowIntegrationTest` | 15 | Assign → check-in → check-out, cancellation release, refunds, sequential + concurrent assignment conflicts |
| `HousekeepingTaskIntegrationTest` | 14 | Cleaning lifecycle, check-out auto-task |
| `ReservationRulesIntegrationTest` | 13 | Date/guest/quantity rules, auto-assign, modification, non-overlapping future assignment |
| `CustomerWorkflowIntegrationTest` | 2 (+ helpers) | Register → verify → login → book → pay → lifecycle E2E, invalid payloads |
| `RoomCleaningStatusIntegrationTest` | 5 | DIRTY→CLEANING→READY, in-house status-change guard |
| `AccessControlMatrixIntegrationTest` | 6 | Endpoint × role authorization matrix, OpenAPI path sync |
| `PaymentServiceImplTest` / `PaymentControllerTest` / `PaymentApiContractIntegrationTest` | 15+ | Payment state flow, receipts, balance |
| `ReservationControllerTest` / `ReservationController` contracts | 11 | Envelopes, pagination, error mapping |

### Coverage added for issue #11 (this issue)

1. `ReservationRulesIntegrationTest#checkInIgnoresNonOverlappingFutureAssignment` — a room pre-assigned to a far-future reservation still checks in a current guest (date-aware assignment).
2. `ReservationServiceImplTest#assignRoomRejectsOverlappingActiveStay` — explicit assignment conflicts when another active stay overlaps the dates.
3. `FrontDeskWorkflowIntegrationTest#sequentialOverlappingAssignmentConflicts` — sequential overlapping assignment → 409, single stay.

Plus the concurrency test was re-anchored: `concurrentRoomAssignmentAllowsOnlyOneWinner` now races **overlapping** windows (one winner), while non-overlapping concurrent assignments are allowed by design.

### Requirement → test mapping

| #11 requirement | Where covered |
|---|---|
| §1 17-step journey | Live audit (§3 below) + `CustomerWorkflowIntegrationTest` E2E |
| §2 API integration | Controller suites + live audit against real HTTP |
| §3 Validation (dates, guests, inventory, transitions, authz) | `ReservationRulesIntegrationTest`, `SecurityIntegrationTest`, `AccessControlMatrixIntegrationTest`, audit V1–V11 |
| §4 Error handling (no internals leaked) | Controller error-envelope tests, audit E1–E3 |
| §5 DB consistency (totals, payments, inventory) | `PaymentFlowIntegrationTest`, audit C1–C7 |
| §6 Coverage report | This section |
| §7 API test results + limitations | Sections 3–4 |

---

## 3. §7 Live API test results (issue #11 audit)

Script: [`tools/audit/issue11_journey_audit.py`](../tools/audit/issue11_journey_audit.py) — drives the running API over HTTP and verifies side effects with direct SQL.

**Result: 77 / 77 checks passed, two consecutive runs (deterministic).**

| Section | Checks | Result | Highlights |
|---|---|---|---|
| Setup | 5 | PASS | Admin registration/promotion, fresh room type + 2 READY rooms per run (isolated inventory) |
| §1 Steps 1–17 | 46 | PASS | Register → verify (email outbox token) → login → hotel/availability → details → reserve (idempotency replay, totals formula) → confirm → pay → balance 0 → receipts → modification (preview/apply/history) → service request → notifications (unread, mark read) → check-in/out (room DIRTY) → review publish/public → cancellation (row kept, inventory unchanged) |
| §3 Validation | 11 | PASS | Bad email/password 400, `checkOut==checkIn`, reversed dates, `adults=0`, unknown type, `roomQuantity>5`, insufficient inventory, zero/over payment, cross-customer 404, anonymous 401, check-in on PENDING → 4xx |
| §4 Error handling | 5 | PASS | 404 envelope with `success=false`, no stack traces/internal details, validation messages clear, no stuck payment rows |
| §5 DB consistency | 7 | PASS | Customer link, totals = subtotal+tax+fees−discount, payments sum, cancellation history, room rows intact, review/service-request ownership |

### Bug found by the audit (fixed on branch `fix/checkin-room-assignment-availability-issue-11`)

- **Symptom**: check-in returned `409 "Rooms are not ready for check-in"` even though availability search showed the room free for those dates.
- **Root cause**: room assignment excluded any room with *any* active stay (date-agnostic), while availability is date-aware. A stay pre-assigned to a far-future reservation froze the room for current check-ins.
- **Fix**: check-in auto-assign uses `findAssignableRoomsForStay` (excludes only *overlapping* stays); the explicit-assignment conflict check compares date windows (`existsOverlappingActiveStay`); the manual room-status guard now blocks only while a guest is actually in-house, so cleaning (DIRTY→CLEANING→READY) still works when a future stay is pre-assigned.
- **Regression tests**: the three tests listed in §2 "Coverage added".

---

## 4. Known limitations & by-design behaviors

1. **Front-desk assignable-room picker is date-agnostic** — `GET /reservations/assignable-rooms` lists READY rooms without stay windows; it may *under-show* rooms that are actually free for a given range (conservative; never over-shows). Check-in auto-assign and availability are date-aware.
2. **Same-day arrivals cannot modify or cancel** — modification cutoff: reservation check-in must be strictly in the future; cancellation additionally enforces the configured cutoff hours. Both return 409 by policy.
3. **Same-day check-in excludes DIRTY/CLEANING rooms** — inventory for today only counts READY rooms (plus reservations), so a room awaiting cleaning is not bookable/check-in-able until cleaning completes.
4. **Inventory-holding statuses**: `PENDING`, `CONFIRMED`, `CHECKED_IN` hold inventory; `CHECKED_OUT`, `CANCELED`, `COMPLETED`, `EXPIRED` do not.
5. **Service-request assign auto-acknowledges** — assigning a request moves it to ACKNOWLEDGED; re-acknowledging returns 400. Allowed categories: `EXTRA_TOWELS`, `ROOM_CLEANING`, `AMENITIES`, `GENERAL_ASSISTANCE`, `OTHER`.
6. **`GET /room-types` requires authentication** — unauthenticated public browsing goes through `GET /availability/search` (embeds type data), `GET /hotel/public`, `GET /reviews/public`.
7. **Idempotency keys must be dashed UUIDs** — otherwise reservation creation returns 400.
8. **One in-house guest per room** — manual room status changes are blocked while a stay is checked in (`Room has an active stay`); status is then managed by check-in/check-out only.

---

## 5. How to reproduce

```bash
# automated suite (342 tests)
./mvnw -o test

# live audit (app must be running on :8080, PostgreSQL container `stayzen-postgres` up)
python3 tools/audit/issue11_journey_audit.py
```

The audit creates its own admin, customer, room type and rooms per run, so it is safe to run repeatedly against a development database.
