-- Extend reservations for availability search, customer reservation creation, and optimistic locking.

ALTER TABLE `reservations`
  ADD COLUMN `adults` int NOT NULL DEFAULT 1,
  ADD COLUMN `children` int NOT NULL DEFAULT 0,
  ADD COLUMN `room_quantity` int NOT NULL DEFAULT 1,
  ADD COLUMN `currency` varchar(3) COLLATE utf8mb4_unicode_ci NOT NULL DEFAULT 'USD',
  ADD COLUMN `idempotency_key` varchar(100) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  ADD COLUMN `version` bigint NOT NULL DEFAULT 0;

ALTER TABLE `reservations`
  ADD UNIQUE KEY `uk_reservations_customer_idempotency` (`customer_id`, `idempotency_key`),
  MODIFY COLUMN `status` enum('CANCELED','CHECKED_IN','CHECKED_OUT','COMPLETED','CONFIRMED','EXPIRED','PENDING') COLLATE utf8mb4_unicode_ci NOT NULL;

ALTER TABLE `reservation_status_history`
  MODIFY COLUMN `new_status` enum('CANCELED','CHECKED_IN','CHECKED_OUT','COMPLETED','CONFIRMED','EXPIRED','PENDING') COLLATE utf8mb4_unicode_ci NOT NULL,
  MODIFY COLUMN `previous_status` enum('CANCELED','CHECKED_IN','CHECKED_OUT','COMPLETED','CONFIRMED','EXPIRED','PENDING') COLLATE utf8mb4_unicode_ci DEFAULT NULL;
