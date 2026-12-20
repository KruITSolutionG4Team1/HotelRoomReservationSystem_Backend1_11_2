CREATE TABLE "room_rate_overrides" (
  "id" bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
  "room_type_id" bigint NOT NULL,
  "rate_date" date NOT NULL,
  "nightly_rate" decimal(12,2) NOT NULL,
  "created_at" timestamp(6) NOT NULL,
  "updated_at" timestamp(6) DEFAULT NULL,
  CONSTRAINT "uk_room_rate_overrides_room_type_date" UNIQUE ("room_type_id","rate_date"),
  CONSTRAINT "fk_room_rate_overrides_room_type" FOREIGN KEY ("room_type_id") REFERENCES "room_types" ("id")
);
CREATE INDEX "idx_room_rate_overrides_date" ON "room_rate_overrides" ("rate_date");
