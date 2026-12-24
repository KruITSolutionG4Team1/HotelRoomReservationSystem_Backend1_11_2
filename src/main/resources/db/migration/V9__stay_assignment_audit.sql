-- Issue #9: physical room assignment audit (who assigned the room and when)

ALTER TABLE "stays"
  ADD COLUMN "assigned_by" bigint,
  ADD COLUMN "assigned_at" timestamp(6);

ALTER TABLE "stays"
  ADD CONSTRAINT "fk_stays_assigned_by"
  FOREIGN KEY ("assigned_by") REFERENCES "users" ("id");

CREATE INDEX "FKstays_assigned_by" ON "stays" ("assigned_by");
