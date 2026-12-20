-- Align room status values with the RoomStatus Java enum (OUT_OF_SERVICE -> MAINTENANCE).

ALTER TABLE "rooms"
  ALTER COLUMN "status" TYPE varchar(50),
  ALTER COLUMN "status" SET DEFAULT 'READY',
  ALTER COLUMN "status" SET NOT NULL;

ALTER TABLE "room_status_history"
  ALTER COLUMN "new_status" TYPE varchar(50),
  ALTER COLUMN "new_status" SET NOT NULL;

ALTER TABLE "room_status_history"
  ALTER COLUMN "previous_status" TYPE varchar(50),
  ALTER COLUMN "previous_status" DROP NOT NULL;

UPDATE "rooms" SET "status" = 'MAINTENANCE' WHERE "status" = 'OUT_OF_SERVICE';
UPDATE "room_status_history" SET "new_status" = 'MAINTENANCE' WHERE "new_status" = 'OUT_OF_SERVICE';
UPDATE "room_status_history" SET "previous_status" = 'MAINTENANCE' WHERE "previous_status" = 'OUT_OF_SERVICE';
