-- Issue #6: payments, receipts and refunds

ALTER TABLE "payments"
  ALTER COLUMN "payment_method" TYPE varchar(50),
  ALTER COLUMN "payment_method" SET NOT NULL,
  ALTER COLUMN "payment_status" TYPE varchar(50),
  ALTER COLUMN "payment_status" SET NOT NULL,
  ALTER COLUMN "payment_status" SET DEFAULT 'PENDING';

ALTER TABLE "payments"
  ADD COLUMN "currency" varchar(3) NOT NULL DEFAULT 'USD',
  ADD COLUMN "version" bigint NOT NULL DEFAULT 0;

ALTER TABLE "refunds"
  ADD COLUMN "currency" varchar(3) NOT NULL DEFAULT 'USD',
  ADD COLUMN "version" bigint NOT NULL DEFAULT 0,
  ADD COLUMN "request_key" varchar(100) DEFAULT NULL;

ALTER TABLE "refunds"
  ADD CONSTRAINT "uk_refunds_request_key" UNIQUE ("request_key"),
  ADD CONSTRAINT "uk_refunds_refund_reference" UNIQUE ("refund_reference");

CREATE INDEX "idx_refunds_payment_status" ON "refunds" ("payment_id","refund_status");
