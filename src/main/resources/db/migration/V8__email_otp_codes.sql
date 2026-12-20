CREATE TABLE "email_otp_codes" (
  "attempts" integer NOT NULL DEFAULT '0',
  "max_attempts" integer NOT NULL DEFAULT '5',
  "is_used" boolean NOT NULL DEFAULT false,
  "created_at" timestamp(6) NOT NULL,
  "expires_at" timestamp(6) NOT NULL,
  "id" bigint GENERATED ALWAYS AS IDENTITY,
  "used_at" timestamp(6) DEFAULT NULL,
  "user_id" bigint NOT NULL,
  "code_hash" varchar(255) NOT NULL,
  PRIMARY KEY ("id")
);

CREATE INDEX "idx_email_otp_codes_user_id" ON "email_otp_codes" ("user_id");
CREATE INDEX "idx_email_otp_codes_code_hash" ON "email_otp_codes" ("code_hash");

ALTER TABLE "email_otp_codes" ADD CONSTRAINT "fk_email_otp_codes_user_id" FOREIGN KEY ("user_id") REFERENCES "users" ("id");
