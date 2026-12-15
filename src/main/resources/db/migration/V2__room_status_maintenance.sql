-- Align room status enum with the RoomStatus Java enum (OUT_OF_SERVICE -> MAINTENANCE).
-- V1 is already applied on existing databases, so the change is delivered as a new migration.

-- 1. Expand the enum so both old and new values are valid during the data conversion.
ALTER TABLE `rooms`
  MODIFY COLUMN `status` enum('CLEANING','DIRTY','OCCUPIED','OUT_OF_SERVICE','MAINTENANCE','READY') COLLATE utf8mb4_unicode_ci NOT NULL DEFAULT 'READY';

ALTER TABLE `room_status_history`
  MODIFY COLUMN `new_status` enum('CLEANING','DIRTY','OCCUPIED','OUT_OF_SERVICE','MAINTENANCE','READY') COLLATE utf8mb4_unicode_ci NOT NULL,
  MODIFY COLUMN `previous_status` enum('CLEANING','DIRTY','OCCUPIED','OUT_OF_SERVICE','MAINTENANCE','READY') COLLATE utf8mb4_unicode_ci DEFAULT NULL;

-- 2. Convert any existing OUT_OF_SERVICE rows to MAINTENANCE.
UPDATE `rooms` SET `status` = 'MAINTENANCE' WHERE `status` = 'OUT_OF_SERVICE';
UPDATE `room_status_history` SET `new_status` = 'MAINTENANCE' WHERE `new_status` = 'OUT_OF_SERVICE';
UPDATE `room_status_history` SET `previous_status` = 'MAINTENANCE' WHERE `previous_status` = 'OUT_OF_SERVICE';

-- 3. Shrink the enum to the final set used by the application.
ALTER TABLE `rooms`
  MODIFY COLUMN `status` enum('CLEANING','DIRTY','OCCUPIED','MAINTENANCE','READY') COLLATE utf8mb4_unicode_ci NOT NULL DEFAULT 'READY';

ALTER TABLE `room_status_history`
  MODIFY COLUMN `new_status` enum('CLEANING','DIRTY','OCCUPIED','MAINTENANCE','READY') COLLATE utf8mb4_unicode_ci NOT NULL,
  MODIFY COLUMN `previous_status` enum('CLEANING','DIRTY','OCCUPIED','MAINTENANCE','READY') COLLATE utf8mb4_unicode_ci DEFAULT NULL;
