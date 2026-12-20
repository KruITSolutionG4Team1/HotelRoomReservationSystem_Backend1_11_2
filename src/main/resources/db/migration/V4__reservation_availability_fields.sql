-- Extend reservations for availability search, customer reservation creation, and optimistic locking.

ALTER TABLE "reservations"
  ADD COLUMN "adults" integer NOT NULL DEFAULT 1,
  ADD COLUMN "children" integer NOT NULL DEFAULT 0,
  ADD COLUMN "room_quantity" integer NOT NULL DEFAULT 1,
  ADD COLUMN "currency" varchar(3) NOT NULL DEFAULT 'USD',
  ADD COLUMN "idempotency_key" varchar(100) DEFAULT NULL,
  ADD COLUMN "version" bigint NOT NULL DEFAULT 0;

ALTER TABLE "reservations"
  ADD CONSTRAINT "uk_reservations_customer_idempotency" UNIQUE ("customer_id", "idempotency_key");

ALTER TABLE "reservations"
  ALTER COLUMN "status" TYPE varchar(50),
  ALTER COLUMN "status" SET NOT NULL;

ALTER TABLE "reservation_status_history"
  ALTER COLUMN "new_status" TYPE varchar(50),
  ALTER COLUMN "new_status" SET NOT NULL;

ALTER TABLE "reservation_status_history"
  ALTER COLUMN "previous_status" TYPE varchar(50),
  ALTER COLUMN "previous_status" DROP NOT NULL;
