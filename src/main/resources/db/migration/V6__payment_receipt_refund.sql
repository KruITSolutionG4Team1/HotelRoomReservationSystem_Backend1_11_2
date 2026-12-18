-- Issue #6: payments, receipts and refunds
-- Expand enums first so existing values stay valid during the migration.

ALTER TABLE `payments`
  MODIFY COLUMN `payment_method` enum('BANK_TRANSFER','CASH','KHQR','SIMULATED_ONLINE') COLLATE utf8mb4_unicode_ci NOT NULL,
  MODIFY COLUMN `payment_status` enum('CANCELED','FAILED','PARTIALLY_REFUNDED','PENDING','REFUNDED','REVERSED','SUCCESSFUL') COLLATE utf8mb4_unicode_ci NOT NULL DEFAULT 'PENDING',
  ADD COLUMN `currency` varchar(3) COLLATE utf8mb4_unicode_ci NOT NULL DEFAULT 'USD',
  ADD COLUMN `version` bigint NOT NULL DEFAULT 0;

ALTER TABLE `refunds`
  ADD COLUMN `currency` varchar(3) COLLATE utf8mb4_unicode_ci NOT NULL DEFAULT 'USD',
  ADD COLUMN `version` bigint NOT NULL DEFAULT 0,
  ADD COLUMN `request_key` varchar(100) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  ADD UNIQUE KEY `uk_refunds_request_key` (`request_key`),
  ADD UNIQUE KEY `uk_refunds_refund_reference` (`refund_reference`),
  ADD KEY `idx_refunds_payment_status` (`payment_id`,`refund_status`);
