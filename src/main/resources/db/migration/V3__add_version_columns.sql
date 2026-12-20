-- Add optimistic-locking version columns for room and room_type updates.

ALTER TABLE "room_types"
  ADD COLUMN "version" bigint NOT NULL DEFAULT 0;

ALTER TABLE "rooms"
  ADD COLUMN "version" bigint NOT NULL DEFAULT 0;
