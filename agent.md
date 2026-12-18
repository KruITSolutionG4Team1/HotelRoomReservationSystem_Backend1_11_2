# Agent Notes — Customer Self-Service APIs (Issue #7)

## Current State
- Repo: `KruITSolutionG4Team1/HotelRoomReservationSystem_Backend1_11_2` (`/Users/cherry/Desktop/hotel_reservation_system`).
- `origin/dev` / local `dev`: `dfff4d6` (`Merge pull request #14 from KruITSolutionG4Team1/feat/payment-receipt-refund-issue-6`).
- Current local branch: `feat/customer-self-service-issue-7`; commit/push completed for the feature branch, PR not opened.
- Issue #6 is closed after verification and merge into `dev` at `dfff4d6`.
- Issue #11 branch was created then deleted on request; do not resume #11 unless explicitly asked.
- Issue #7 is open; implementation is committed and pushed on the feature branch, pending merge.
- Full issue #7 verification and GitHub documentation update are complete.

## Delivered Scope
- Customer profile: authenticated GET/PUT; update only `fullName`, `phone`, `profileImage`; phone normalized to E.164; role/permissions and account status are not customer-editable.
- My Bookings: customer-owned reservation list with status filter, detail with dates, room type, guest, price, payment summary, and reservation status history.
- Booking modification: preview/apply flow for eligible `PENDING`/`CONFIRMED` reservations before check-in; validates dates, guest counts, room quantity, room capacity, hotel cutoff, and availability; recalculates price; can update dates, guest counts, room quantity, room type, special requests, reason, and primary guest details.
- Booking cancellation: eligible `PENDING`/`CONFIRMED` reservations before check-in; applies configured cutoff/fee percentage; preserves status history; sets cancellation reason and actor; creates in-app notification; never issues a refund automatically.
- Refund coordination: cancellation response reports fee, fee amount, and `refundEligible`; refunds must be submitted/approved/processed through the issue #6 `/api/v1/refunds` workflow.
- Guest service requests: customer create/list/detail/status tracking; allowed categories `EXTRA_TOWELS`, `ROOM_CLEANING`, `AMENITIES`, `GENERAL_ASSISTANCE`, `OTHER`; staff assign/acknowledge/start/complete/cancel with customer notifications.
- Reviews: submit only for owned `COMPLETED`/`CHECKED_OUT` reservations; one review per reservation; rating 1–5; new reviews start `PENDING`; my reviews and public `PUBLISHED` reviews are paginated; admin publish/hide moderation.
- Notifications: authenticated list with optional `read` filter, unread count, mark one read, mark all read; in-app records only, no external delivery provider.
- Fetch API support: all customer-scoped profile, booking, modification, cancellation, service request, review, and notification endpoints are exposed under `/api/v1`.

## Implemented API Contract
Base path: `/api/v1`

Customer profile:
- `GET /me/profile`
- `PUT /me/profile` — body `{ "fullName": "...", "phone": "...", "profileImage": "..." }`.

Customer reservations:
- `GET /me/reservations?status={ReservationStatus}&page=0&size=10`
- `GET /me/reservations/{bookingReference}`
- `POST /me/reservations/{bookingReference}/modification-preview`
- `PATCH /me/reservations/{bookingReference}`
- `POST /me/reservations/{bookingReference}/cancel` — optional body `{ "reason": "..." }`.

Modification body:
- `{ "checkInDate": "YYYY-MM-DD", "checkOutDate": "YYYY-MM-DD", "adults": 1, "children": 0, "roomQuantity": 1, "roomTypeId": 0, "specialRequests": "...", "reason": "...", "guest": { "fullName": "...", "email": "...", "phone": "..." } }`
- `roomTypeId`, `guest`, `specialRequests`, and `reason` are optional.

Guest service requests:
- `POST /service-requests` — body `{ "reservationId": 0, "category": "EXTRA_TOWELS", "title": "...", "description": "..." }`; `reservationId` and `description` are optional.
- `GET /service-requests?status={ServiceRequestStatus}&page=0&size=10`
- `GET /service-requests/{requestId}`.

Staff service request coordination:
- `GET /staff/service-requests`, `GET /staff/service-requests/{requestId}`
- `PATCH /staff/service-requests/{requestId}/assign`
- `POST /staff/service-requests/{requestId}/acknowledge`
- `POST /staff/service-requests/{requestId}/start`
- `POST /staff/service-requests/{requestId}/complete`
- `POST /staff/service-requests/{requestId}/cancel`.

Reviews:
- `POST /reviews` — body `{ "reservationId": 0, "rating": 5, "comment": "..." }`.
- `GET /reviews/mine?page=0&size=10` — CUSTOMER only.
- `GET /reviews/public?page=0&size=10` — public.
- `GET /staff/reviews?page=0&size=10` — pending moderation queue, ADMIN/SUPER_ADMIN.
- `POST /staff/reviews/{reviewId}/publish` — ADMIN/SUPER_ADMIN.
- `POST /staff/reviews/{reviewId}/hide` — ADMIN/SUPER_ADMIN.

Notifications:
- `GET /notifications?read=true|false&page=0&size=10`
- `GET /notifications/unread-count`
- `PATCH /notifications/{notificationId}/read`
- `PATCH /notifications/read-all`.

Paginated responses use `{ "items": [...], "page": 0, "size": 10, "totalItems": 0, "totalPages": 0, "hasNext": false, "hasPrevious": false }` inside `data`.

## Access Control / Validation
- Customer endpoints are `@PreAuthorize("hasRole('CUSTOMER')")` and resolve identity from JWT principal, not request body.
- Customers cannot access another customer's reservations, service requests, reviews, notifications, payments, or refunds.
- `GET /reviews/public` is `permitAll()`.
- Review moderation is ADMIN/SUPER_ADMIN only.
- Staff service requests allow ADMIN/SUPER_ADMIN or STAFF with `DUTY_FRONT_DESK`/`DUTY_HOUSEKEEPING`.
- Modification/cancellation only allow `PENDING`/`CONFIRMED`, reject expired pending reservations, and require check-in to be in the future.
- Modification validates stay dates, guest counts, room quantity, room capacity, room type active status, and available rooms for the selected dates.
- Cancellation does not automatically create a refund; it reports eligibility and the existing BE-06 refund workflow must be used.
- Review eligibility is `COMPLETED` or `CHECKED_OUT`; duplicate reviews for a reservation are rejected.
- Public reviews show only `PUBLISHED`; customer reviews start `PENDING`.
- Notification creation is in-app only via `NotificationService`; no email/SMS/push delivery is implied.

## Important Config / Decisions
- `app.customer-reservation.modification.cutoff-hours=${APP_CUSTOMER_MODIFICATION_CUTOFF_HOURS:0}`
- `app.customer-reservation.cancellation.cutoff-hours=${APP_CUSTOMER_CANCELLATION_CUTOFF_HOURS:0}`
- `app.customer-reservation.cancellation.fee-percent=${APP_CUSTOMER_CANCELLATION_FEE_PERCENT:0.00}`
- Default policies are permissive (zero cutoff/fee) pending hotel operations approval.
- Booking limits from #7-adjacent config: max 30 nights, 12 adults, 10 children, 12 guests per booking, 5 rooms per booking.
- Main config uses `spring.jpa.hibernate.ddl-auto=validate`; test config uses H2 with Flyway disabled.
- Payment/refund behavior remains governed by issue #6 notes: `SUCCESSFUL` is internal PAID; `KHQR` is future-only; balance is `totalAmount - collected payments + processed refunds`.

## Key Files
- Controllers: `src/main/java/com/hotel/hotel_reservation_system/controller/CustomerProfileController.java`, `CustomerReservationController.java`, `ServiceRequestController.java`, `StaffServiceRequestController.java`, `ReviewController.java`, `StaffReviewController.java`, `NotificationController.java`
- Services: `src/main/java/com/hotel/hotel_reservation_system/service/impl/UserServiceImpl.java`, `CustomerReservationServiceImpl.java`, `ServiceRequestServiceImpl.java`, `ReviewServiceImpl.java`, `NotificationServiceImpl.java`
- Policies/config: `src/main/java/com/hotel/hotel_reservation_system/service/impl/ReservationModificationPolicyImpl.java`, `ReservationCancellationPolicyImpl.java`, `BookingPolicyServiceImpl.java`, `config/CustomerReservationProperties.java`
- DTOs: `src/main/java/com/hotel/hotel_reservation_system/dto/request/user/UpdateProfileRequest.java`, `dto/request/reservation/UpdateReservationRequest.java`, `dto/request/reservation/CancelReservationRequest.java`, `dto/request/service_request/CreateServiceRequest.java`, `dto/request/review/CreateReviewRequest.java`
- Responses: `src/main/java/com/hotel/hotel_reservation_system/dto/response/common/PageResponse.java`, `dto/response/reservation/*`, `dto/response/service_request/*`, `dto/response/review/*`, `dto/response/notification/*`
- Tests: `src/test/java/com/hotel/hotel_reservation_system/controller/CustomerWorkflowIntegrationTest.java`, `SecurityIntegrationTest.java`, `src/test/java/com/hotel/hotel_reservation_system/service/ReviewServiceImplTest.java`

## Verification
- `./mvnw -o -q -DskipTests test-compile` passed.
- `./mvnw -o -q -Dtest=CustomerWorkflowIntegrationTest,ReviewServiceImplTest,SecurityIntegrationTest test` passed.
- E2E test uses real HTTP MockMvc calls, real JWT login, mocked `EmailService`, H2 `customer_workflow`, and `app.payment.simulation-mode=APPROVE`.
- E2E coverage includes profile, availability, reservation, simulated payment/receipt, my bookings, modification, service request lifecycle, reservation lifecycle, review submission/publication, notifications, cancellation/refund coordination, invalid payloads, cross-customer access, and role rejection.
- Modification/cancellation checks use future-dated reservations; same-day reservations are used only for check-in/check-out lifecycle because check-in is date-restricted.
- Full `./mvnw -o -q clean test` passed: 36 reports, 198 tests, 0 failures, 0 errors, 0 skipped.
- `git diff --check` passed.

## Branches
- `origin/dev` / `dev`: present locally at `dfff4d6`.
- `feat/customer-self-service-issue-7`: current feature branch with issue #7 changes committed and pushed.
- Issue #6 code was committed/pushed separately as `dfff4d6` and issue #6 is closed.
- No issue #11 branch should remain.

## Pending Before Merge / Production
- Open PR from `feat/customer-self-service-issue-7` into `dev` only when explicitly requested.
- Confirm frontend payloads match the documented contract; current E2E tests use documented payloads because no frontend sample was provided.
- Get hotel operations approval for modification/cancellation cutoff and cancellation fee values; defaults are zero.
- Confirm whether a dedicated immutable service-request status history table is required; current implementation tracks current status plus notifications.
- Do not add real payment gateway, card collection, or external notification delivery unless explicitly approved.
