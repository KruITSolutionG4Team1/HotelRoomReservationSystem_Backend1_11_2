# Agent Notes — Payments, Receipts & Refunds (Issue #6)

## Current State
- Repo: `KruITSolutionG4Team1/HotelRoomReservationSystem_Backend1_11_2` (`/Users/cherry/Desktop/hotel_reservation_system`)
- `origin/dev` / local `dev`: `1362eac` (`Merge pull request #13 from KruITSolutionG4Team1/feat/reservation-lifecycle-be08`).
- Current local branch: `feat/payment-receipt-refund-issue-6`; HEAD commit `c3755d6` (`docs: move agent notes to issue #6 branch`).
- Branch is local-only; issue #6 implementation is still uncommitted in the working tree.
- Issue #6 acceptance criteria are checked and the API contract was added to the GitHub issue.
- No real payment gateway/Bakong integration. `KHQR` is retained for future integration only.

## Delivered Scope
- Payment APIs: record CASH/BANK_TRANSFER, simulated initiate/settle, status workflow, detail/list/history, reservation balance.
- Payment methods: `CASH`, `BANK_TRANSFER`, `SIMULATED_ONLINE`; `KHQR` enum/migration kept but rejected by the recording endpoint.
- Receipt APIs: JSON receipt by payment id or receipt number; PDF receipt by payment id or receipt number.
- PDF receipts: structured hotel header, billing/reservation section, paid amount/status panel, details table, hotel contact, simulated notice, footer, safe `attachment` filename, `Cache-Control: no-store`.
- Refund APIs: submit request, detail/history, approve, reject, process.
- Backend validation: reservation exists/payable, amount <= outstanding balance, max payment amount, duplicate keys, eligible refund amount, status transitions, role/ownership checks.
- Concurrency/idempotency hardening: reservation row lock before simulated settlement/intent, payment row lock, mandatory UUID idempotency/request keys.
- Simulated payment config: APPROVE/DECLINE mode and optional artificial delay.
- DB migration `V6__payment_receipt_refund.sql`.

## Key Endpoints / Rules
- Base path: `/api/v1`.
- `POST /payments`: ADMIN/SUPER_ADMIN or STAFF `DUTY_FRONT_DESK`; requires `idempotencyKey`; CASH/BANK_TRANSFER only; BANK_TRANSFER requires `transactionReference`.
- `POST /payments/simulated/initiate`: authenticated customer for own reservation or operational staff; requires `idempotencyKey`; returns PENDING intent + `simulationReference`.
- `POST /payments/simulated/{paymentId}/settle`: body `{ "simulationReference": "..." }`; backend decides approve/decline; marks SUCCESSFUL or FAILED.
- `POST /payments/{paymentId}/status`: operational staff only; cannot manually set `SUCCESSFUL`.
- `GET /payments/{paymentId}`, `GET /payments`, `GET /payments/reservations/{bookingReference}`, `GET /payments/reservations/{bookingReference}/balance`.
- `GET /payments/{paymentId}/receipt`, `GET /payments/{paymentId}/receipt/pdf`, `GET /receipts/{receiptNumber}`, `GET /receipts/{receiptNumber}/pdf`.
- `POST /refunds`: owner/admin/super-admin; requires `requestKey`; amount cannot exceed eligible paid amount.
- `POST /refunds/{refundId}/approve|reject|process`: ADMIN/SUPER_ADMIN only.
- Receipts are available only after collected payments with a generated receipt number.
- `SUCCESSFUL` is the internal PAID state. Do not rename it without coordinated frontend/backend migration.
- No real card details are collected or stored.

## Important Config / Decisions
- `app.payment.receipt-prefix=RCPT`, `refund-reference-prefix=RFND`, `simulation-reference-prefix=SIM`, `max-payment-amount=1000000.00`.
- `app.payment.simulation-mode=${APP_PAYMENT_SIMULATION_MODE:APPROVE}`.
- `app.payment.simulation-delay-ms=${APP_PAYMENT_SIMULATION_DELAY_MS:0}`.
- Main config uses `spring.jpa.hibernate.ddl-auto=validate`; V6 migration must match entities.
- Test config uses H2 with Flyway disabled; migration test uses Testcontainers and is skipped without Docker.
- Balance formula: `totalAmount - collected payments + processed refunds`.
- Eligible refund subtracts PENDING/APPROVED/PROCESSED refunds for the payment.
- PDF is generated without a new dependency using a minimal raw PDF writer; no remote logo/image fetching.

## Key Files
- Controllers: `src/main/java/com/hotel/hotel_reservation_system/controller/PaymentController.java`, `.../controller/RefundController.java`, `.../controller/ReceiptController.java`
- Services: `.../service/impl/PaymentServiceImpl.java`, `.../service/impl/RefundServiceImpl.java`, `.../service/impl/ReceiptServiceImpl.java`, `.../service/impl/SimulatedPaymentServiceImpl.java`, `.../service/ReceiptPdfGenerator.java`
- Support services: `.../service/PaymentAccessService.java`, `.../service/PaymentLedgerService.java`, `.../service/PaymentSimulationService.java`, `.../service/ReceiptService.java`
- Config/enums: `.../config/PaymentProperties.java`, `.../enums/SimulationMode.java`, `PaymentMethod.java`, `PaymentStatus.java`, `RefundStatus.java`
- DTOs: `.../dto/request/payment/*`, `.../dto/request/refund/*`, `.../dto/response/payment/*`, `.../dto/response/refund/*`
- Data/model: `.../model/Payment.java`, `.../model/Refund.java`, `.../repository/PaymentRepository.java`, `.../repository/RefundRepository.java`
- Migration: `src/main/resources/db/migration/V6__payment_receipt_refund.sql`
- Tests: `src/test/java/com/hotel/hotel_reservation_system/controller/PaymentApiContractIntegrationTest.java`, `PaymentControllerTest.java`, `RefundControllerTest.java`, `ReceiptControllerTest.java`, `SecurityIntegrationTest.java`
- Tests: `src/test/java/com/hotel/hotel_reservation_system/service/PaymentFlowIntegrationTest.java`, `PaymentServiceImplTest.java`, `RefundServiceImplTest.java`, `SimulatedPaymentServiceImplTest.java`, `ReceiptPdfGeneratorTest.java`
- Tests: `src/test/java/com/hotel/hotel_reservation_system/enums/PaymentStatusFlowTest.java`, `DatabaseMigrationTest.java`

## Verification (passed)
- `./mvnw -o -q -DskipTests test-compile` passed.
- `./mvnw -o -q clean test` → 189 tests, 0 failures, 0 errors.
- `git diff --check` clean.
- HTTP contract/E2E tests send raw JSON + Bearer JWTs covering auth, ownership, idempotency, simulated settlement, receipts/PDF downloads, and refund workflow.
- Issue #6 GitHub body: 11/11 acceptance criteria checked and API contract documented.

## Branches
- `origin/dev` / `dev`: present locally at `1362eac`.
- `feat/payment-receipt-refund-issue-6`: local branch at `c3755d6`, not pushed.
- Issue #6 code/test/migration changes are uncommitted and must be committed before a PR to `dev`.

## Pending Before Merge / Production
- Commit, push, and open PR from `feat/payment-receipt-refund-issue-6` into `dev`.
- Confirm frontend payloads exactly match the documented contract; current E2E tests use documented payloads because no frontend sample was provided.
- Apply V6 on staging with `ddl-auto=validate`; verify columns/constraints against MySQL.
- Get hotel operations/design approval for official receipt branding/template and required contact fields.
- Run load/concurrency review for duplicate settlement/refund submissions.
- Do not add Bakong/real gateway integration unless explicitly approved by the team.
