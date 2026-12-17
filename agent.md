# Agent Notes — Availability & Reservation (Issue #5 P0)

## Current State
- Repo: `KruITSolutionG4Team1/HotelRoomReservationSystem_Backend1_11_2` (`/Users/cherry/Desktop/hotel_reservation_system`)
- `origin/dev` contains merged P0 work: `f860ae6` (`Merge feat/reservation-lifecycle-hardening into dev`).
- Current local branch: `feat/reservation-lifecycle-hardening` (clean, tracks origin). Start new work from updated `dev`.
- No uncommitted P0 code; smoke/load temp DB records were cleaned.

## Delivered Scope
- Availability search + room-type availability APIs.
- Reservation quote (backend-priced), create, detail, confirm, cancel, check-in APIs.
- PENDING hold + scheduled expiry job + reservation status history/timeline.
- Config-driven pricing/limits/hold settings and room-rate overrides.
- Validation, ownership/role checks, and same-day housekeeping availability/check-in guard.
- DB migrations `V4__reservation_availability_fields.sql`, `V5__room_rate_overrides.sql`.

## Key Endpoints / Rules
- `GET /api/v1/availability/search` (public): `checkInDate`, `checkOutDate`, `adults`, `children`, `roomQuantity`, optional `roomTypeId/category/facilityIds`.
- `GET /api/v1/availability/room-types/{roomTypeId}` (public): `checkInDate`, `checkOutDate`.
- `POST /api/v1/reservations/quote` (public): priced by backend only.
- `POST /api/v1/reservations` (auth CUSTOMER/ADMIN/SUPER_ADMIN/FRONT_DESK flow as coded): requires guest, supports UUID `idempotencyKey`; rechecks availability in transaction/lock.
- `GET /api/v1/reservations/{bookingReference}`: owner/admin/super-admin, or staff FRONT_DESK/HOUSEKEEPING.
- `POST /api/v1/reservations/{bookingReference}/confirm|check-in`: ADMIN/SUPER_ADMIN or STAFF `DUTY_FRONT_DESK`.
- `POST /api/v1/reservations/{bookingReference}/cancel`: owner or operational staff.
- Inventory rule: `[check_in_date, check_out_date)`; blocking statuses `PENDING` (not expired), `CONFIRMED`, `CHECKED_IN`; excludes inactive/maintenance rooms; same-day blocks `DIRTY`/`CLEANING`.
- Pricing is backend-calculated (base rate/overrides, nights, rooms, fees/discount/tax, currency). Frontend totals are not trusted.

## Important Config / Decisions
- `app.reservation.*` in `application.properties` (env-backed): tax `0.10`, currency `USD`, service fee `0.00`, discount `0.00`, max nights `30`, adults `12`, children `10`, guests `12`, rooms `5`, hold `15` min, expiry delay `60000` ms, batch `200`.
- Keep `CANCELED` spelling (matches code + V4/V5). `CHECKED_OUT/COMPLETED` exist in enum but no full flow endpoint yet (future BE-08/09).
- Search/quote currently public by design; add gateway/rate limiting before prod exposure.
- SpringDoc enabled; `spring.jpa.open-in-view=false` unchanged.

## Key Files
- Controllers: `src/main/java/com/hotel/hotel_reservation_system/controller/AvailabilityController.java`, `.../controller/ReservationController.java`
- Services: `.../service/impl/AvailabilityServiceImpl.java`, `.../service/impl/ReservationServiceImpl.java`, `.../service/impl/ReservationPricingServiceImpl.java`, `.../service/impl/BookingPolicyServiceImpl.java`
- Config: `.../config/ReservationPricingProperties.java`, `ReservationBookingProperties.java`, `ReservationOperationsProperties.java`
- Data/model: `.../model/Reservation.java`, `RoomRateOverride.java`, `.../repository/ReservationRepository.java`, `RoomRateOverrideRepository.java`, `ReservationStatusHistoryRepository.java`
- Scheduler: `.../scheduler/ReservationExpiryScheduler.java`
- Migrations: `src/main/resources/db/migration/V4__reservation_availability_fields.sql`, `V5__room_rate_overrides.sql`
- Tests: `src/test/java/com/hotel/hotel_reservation_system/service/ReservationRulesIntegrationTest.java`, `ReservationServiceImplTest.java`, `AvailabilityServiceImplTest.java`, controller tests, `DatabaseMigrationTest.java`

## Verification (passed)
- `./mvnw -o -q clean test` → 106 tests, 0 failures, 0 errors.
- Runtime smoke (`/tmp/opencode api_smoke.py` equivalent) and load/concurrency script passed; smoke/load data cleaned.

## Branches Pushed
- `origin/dev` (merged P0)
- `origin/feat/availability-pricing-foundation`
- `origin/feat/reservation-api`
- `origin/feat/reservation-lifecycle-hardening`
- `origin/backup/availability-reservation-p0`

## Pending Before Production
- Confirm real prod `app.reservation.*` values (tax/currency/fees/discount/hold/limits).
- Apply V4/V5 migrations on staging/backup first, then prod; verify schema/app health.
- Confirm public search/quote policy + gateway rate limiting.
- Confirm FE contract field names (`checkOutDate`, `roomQuantity`, UUID `idempotencyKey`) and status naming with BE/FE.
- Optional cleanup: remove unused duplicate DTOs under `dto/request/availability` in a small follow-up PR.
