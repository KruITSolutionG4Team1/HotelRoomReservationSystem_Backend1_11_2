DROP TABLE IF EXISTS "additional_charges" CASCADE;
DROP TABLE IF EXISTS "audit_logs" CASCADE;
DROP TABLE IF EXISTS "cleaning_tasks" CASCADE;
DROP TABLE IF EXISTS "email_outbox" CASCADE;
DROP TABLE IF EXISTS "email_verification_tokens" CASCADE;
DROP TABLE IF EXISTS "facilities" CASCADE;
DROP TABLE IF EXISTS "guests" CASCADE;
DROP TABLE IF EXISTS "hotel_facilities" CASCADE;
DROP TABLE IF EXISTS "hotel_images" CASCADE;
DROP TABLE IF EXISTS "hotel_profile" CASCADE;
DROP TABLE IF EXISTS "maintenance_records" CASCADE;
DROP TABLE IF EXISTS "notifications" CASCADE;
DROP TABLE IF EXISTS "password_reset_tokens" CASCADE;
DROP TABLE IF EXISTS "payments" CASCADE;
DROP TABLE IF EXISTS "refresh_tokens" CASCADE;
DROP TABLE IF EXISTS "refunds" CASCADE;
DROP TABLE IF EXISTS "reservation_guests" CASCADE;
DROP TABLE IF EXISTS "reservation_status_history" CASCADE;
DROP TABLE IF EXISTS "reservations" CASCADE;
DROP TABLE IF EXISTS "reviews" CASCADE;
DROP TABLE IF EXISTS "room_status_history" CASCADE;
DROP TABLE IF EXISTS "room_type_facilities" CASCADE;
DROP TABLE IF EXISTS "room_type_images" CASCADE;
DROP TABLE IF EXISTS "room_types" CASCADE;
DROP TABLE IF EXISTS "rooms" CASCADE;
DROP TABLE IF EXISTS "service_requests" CASCADE;
DROP TABLE IF EXISTS "stays" CASCADE;
DROP TABLE IF EXISTS "system_settings" CASCADE;
DROP TABLE IF EXISTS "telegram_notifications" CASCADE;
DROP TABLE IF EXISTS "users" CASCADE;

CREATE TABLE "additional_charges" (
  "quantity" decimal(10,2) NOT NULL,
  "total_amount" decimal(12,2) NOT NULL,
  "unit_price" decimal(12,2) NOT NULL,
  "charged_by" bigint NOT NULL,
  "created_at" timestamp(6) NOT NULL,
  "id" bigint GENERATED ALWAYS AS IDENTITY,
  "reservation_id" bigint NOT NULL,
  "updated_at" timestamp(6) DEFAULT NULL,
  "title" varchar(150) NOT NULL,
  "description" text,
  PRIMARY KEY ("id")
);

CREATE TABLE "audit_logs" (
  "actor_id" bigint DEFAULT NULL,
  "created_at" timestamp(6) NOT NULL,
  "entity_id" bigint DEFAULT NULL,
  "id" bigint GENERATED ALWAYS AS IDENTITY,
  "ip_address" varchar(45) DEFAULT NULL,
  "action" varchar(100) NOT NULL,
  "entity_type" varchar(100) NOT NULL,
  "user_agent" varchar(500) DEFAULT NULL,
  "details" text,
  "new_values" jsonb DEFAULT NULL,
  "old_values" jsonb DEFAULT NULL,
  PRIMARY KEY ("id")
);

CREATE TABLE "cleaning_tasks" (
  "assigned_at" timestamp(6) DEFAULT NULL,
  "assigned_to" bigint DEFAULT NULL,
  "completed_at" timestamp(6) DEFAULT NULL,
  "completed_by" bigint DEFAULT NULL,
  "created_at" timestamp(6) NOT NULL,
  "created_by" bigint DEFAULT NULL,
  "id" bigint GENERATED ALWAYS AS IDENTITY,
  "room_id" bigint NOT NULL,
  "started_at" timestamp(6) DEFAULT NULL,
  "started_by" bigint DEFAULT NULL,
  "updated_at" timestamp(6) DEFAULT NULL,
  "task_description" text,
  "status" varchar(50) NOT NULL DEFAULT 'PENDING',
  PRIMARY KEY ("id")
);

CREATE TABLE "email_outbox" (
  "retry_count" integer NOT NULL DEFAULT '0',
  "created_at" timestamp(6) NOT NULL,
  "id" bigint GENERATED ALWAYS AS IDENTITY,
  "scheduled_at" timestamp(6) DEFAULT NULL,
  "sent_at" timestamp(6) DEFAULT NULL,
  "updated_at" timestamp(6) DEFAULT NULL,
  "user_id" bigint DEFAULT NULL,
  "template_name" varchar(100) DEFAULT NULL,
  "recipient_email" varchar(150) NOT NULL,
  "last_error" text,
  "subject" varchar(255) NOT NULL,
  "payload" jsonb DEFAULT NULL,
  "status" varchar(50) NOT NULL DEFAULT 'PENDING',
  PRIMARY KEY ("id")
);

CREATE TABLE "email_verification_tokens" (
  "is_used" boolean NOT NULL DEFAULT false,
  "created_at" timestamp(6) NOT NULL,
  "expires_at" timestamp(6) NOT NULL,
  "id" bigint GENERATED ALWAYS AS IDENTITY,
  "used_at" timestamp(6) DEFAULT NULL,
  "user_id" bigint NOT NULL,
  "token_hash" varchar(255) NOT NULL,
  PRIMARY KEY ("id"),
  CONSTRAINT "uk_email_verification_token_hash" UNIQUE ("token_hash")
);

CREATE TABLE "facilities" (
  "is_active" boolean NOT NULL DEFAULT true,
  "created_at" timestamp(6) NOT NULL,
  "id" bigint GENERATED ALWAYS AS IDENTITY,
  "icon" varchar(100) DEFAULT NULL,
  "name" varchar(100) NOT NULL,
  "description" text,
  PRIMARY KEY ("id"),
  CONSTRAINT "uk_facilities_name" UNIQUE ("name")
);

CREATE TABLE "guests" (
  "created_at" timestamp(6) NOT NULL,
  "id" bigint GENERATED ALWAYS AS IDENTITY,
  "updated_at" timestamp(6) DEFAULT NULL,
  "user_id" bigint DEFAULT NULL,
  "phone" varchar(30) DEFAULT NULL,
  "identity_type" varchar(50) DEFAULT NULL,
  "identity_number" varchar(100) DEFAULT NULL,
  "nationality" varchar(100) DEFAULT NULL,
  "email" varchar(150) DEFAULT NULL,
  "full_name" varchar(150) NOT NULL,
  PRIMARY KEY ("id"),
  CONSTRAINT "uk_guests_user_id" UNIQUE ("user_id")
);

CREATE TABLE "hotel_facilities" (
  "facility_id" bigint NOT NULL,
  "hotel_id" bigint NOT NULL,
  PRIMARY KEY ("facility_id","hotel_id")
);

CREATE TABLE "hotel_images" (
  "display_order" integer NOT NULL DEFAULT '0',
  "is_primary" boolean NOT NULL DEFAULT false,
  "created_at" timestamp(6) NOT NULL,
  "hotel_id" bigint NOT NULL,
  "id" bigint GENERATED ALWAYS AS IDENTITY,
  "image_url" varchar(500) NOT NULL,
  "caption" varchar(255) DEFAULT NULL,
  PRIMARY KEY ("id")
);

CREATE TABLE "hotel_profile" (
  "check_in_time" time DEFAULT NULL,
  "check_out_time" time DEFAULT NULL,
  "singleton_key" integer NOT NULL DEFAULT '1',
  "tax_rate" decimal(5,2) NOT NULL DEFAULT '12.00',
  "created_at" timestamp(6) NOT NULL,
  "id" bigint GENERATED ALWAYS AS IDENTITY,
  "updated_at" timestamp(6) DEFAULT NULL,
  "phone" varchar(30) DEFAULT NULL,
  "city" varchar(100) DEFAULT NULL,
  "country" varchar(100) DEFAULT NULL,
  "email" varchar(150) DEFAULT NULL,
  "hotel_name" varchar(200) NOT NULL,
  "address" varchar(500) DEFAULT NULL,
  "logo_url" varchar(500) DEFAULT NULL,
  "cancellation_policy" text,
  "description" text,
  "other_policies" text,
  "payment_policy" text,
  "website" varchar(255) DEFAULT NULL,
  PRIMARY KEY ("id"),
  CONSTRAINT "uk_hotel_profile_singleton_key" UNIQUE ("singleton_key")
);

CREATE TABLE "maintenance_records" (
  "assigned_to" bigint DEFAULT NULL,
  "created_at" timestamp(6) NOT NULL,
  "id" bigint GENERATED ALWAYS AS IDENTITY,
  "reported_at" timestamp(6) NOT NULL,
  "reported_by" bigint NOT NULL,
  "resolved_at" timestamp(6) DEFAULT NULL,
  "room_id" bigint NOT NULL,
  "started_at" timestamp(6) DEFAULT NULL,
  "updated_at" timestamp(6) DEFAULT NULL,
  "priority" varchar(30) DEFAULT NULL,
  "title" varchar(200) NOT NULL,
  "description" text,
  "resolution_notes" text,
  "status" varchar(50) NOT NULL DEFAULT 'OPEN',
  PRIMARY KEY ("id")
);

CREATE TABLE "notifications" (
  "is_read" boolean NOT NULL DEFAULT false,
  "created_at" timestamp(6) NOT NULL,
  "id" bigint GENERATED ALWAYS AS IDENTITY,
  "read_at" timestamp(6) DEFAULT NULL,
  "related_entity_id" bigint DEFAULT NULL,
  "user_id" bigint NOT NULL,
  "related_entity_type" varchar(100) DEFAULT NULL,
  "title" varchar(200) NOT NULL,
  "message" text NOT NULL,
  "type" varchar(50) NOT NULL,
  PRIMARY KEY ("id")
);

CREATE TABLE "password_reset_tokens" (
  "is_used" boolean NOT NULL DEFAULT false,
  "created_at" timestamp(6) NOT NULL,
  "expires_at" timestamp(6) NOT NULL,
  "id" bigint GENERATED ALWAYS AS IDENTITY,
  "used_at" timestamp(6) DEFAULT NULL,
  "user_id" bigint NOT NULL,
  "token_hash" varchar(255) NOT NULL,
  PRIMARY KEY ("id"),
  CONSTRAINT "uk_password_reset_token_hash" UNIQUE ("token_hash")
);

CREATE TABLE "payments" (
  "amount" decimal(12,2) NOT NULL,
  "created_at" timestamp(6) NOT NULL,
  "id" bigint GENERATED ALWAYS AS IDENTITY,
  "paid_at" timestamp(6) DEFAULT NULL,
  "recorded_by" bigint DEFAULT NULL,
  "reservation_id" bigint NOT NULL,
  "updated_at" timestamp(6) DEFAULT NULL,
  "verified_by" bigint DEFAULT NULL,
  "receipt_number" varchar(80) DEFAULT NULL,
  "idempotency_key" varchar(100) DEFAULT NULL,
  "transaction_reference" varchar(255) DEFAULT NULL,
  "payment_method" varchar(50) NOT NULL,
  "payment_status" varchar(50) NOT NULL DEFAULT 'PENDING',
  "payment_type" varchar(50) NOT NULL,
  PRIMARY KEY ("id"),
  CONSTRAINT "uk_payments_receipt_number" UNIQUE ("receipt_number"),
  CONSTRAINT "uk_payments_idempotency_key" UNIQUE ("idempotency_key")
);

CREATE TABLE "refresh_tokens" (
  "is_revoked" boolean NOT NULL DEFAULT false,
  "created_at" timestamp(6) NOT NULL,
  "expires_at" timestamp(6) NOT NULL,
  "id" bigint GENERATED ALWAYS AS IDENTITY,
  "revoked_at" timestamp(6) DEFAULT NULL,
  "user_id" bigint NOT NULL,
  "token_hash" varchar(255) NOT NULL,
  PRIMARY KEY ("id"),
  CONSTRAINT "uk_refresh_token_hash" UNIQUE ("token_hash")
);

CREATE TABLE "refunds" (
  "amount" decimal(12,2) NOT NULL,
  "completed_at" timestamp(6) DEFAULT NULL,
  "created_at" timestamp(6) NOT NULL,
  "id" bigint GENERATED ALWAYS AS IDENTITY,
  "payment_id" bigint NOT NULL,
  "requested_by" bigint NOT NULL,
  "reservation_id" bigint NOT NULL,
  "reviewed_at" timestamp(6) DEFAULT NULL,
  "reviewed_by" bigint DEFAULT NULL,
  "updated_at" timestamp(6) DEFAULT NULL,
  "reason" text NOT NULL,
  "refund_reference" varchar(255) DEFAULT NULL,
  "refund_status" varchar(50) NOT NULL DEFAULT 'PENDING',
  PRIMARY KEY ("id")
);

CREATE TABLE "reservation_guests" (
  "is_primary" boolean NOT NULL,
  "guest_id" bigint NOT NULL,
  "reservation_id" bigint NOT NULL,
  PRIMARY KEY ("guest_id","reservation_id")
);

CREATE TABLE "reservation_status_history" (
  "changed_by" bigint DEFAULT NULL,
  "created_at" timestamp(6) NOT NULL,
  "id" bigint GENERATED ALWAYS AS IDENTITY,
  "reservation_id" bigint NOT NULL,
  "reason" text,
  "new_status" varchar(50) NOT NULL,
  "previous_status" varchar(50) DEFAULT NULL,
  PRIMARY KEY ("id")
);

CREATE TABLE "reservations" (
  "additional_fees" decimal(12,2) NOT NULL,
  "check_in_date" date NOT NULL,
  "check_out_date" date NOT NULL,
  "discount_amount" decimal(12,2) NOT NULL,
  "guest_count" integer NOT NULL,
  "nightly_rate" decimal(12,2) NOT NULL,
  "number_of_nights" integer NOT NULL,
  "subtotal" decimal(12,2) NOT NULL,
  "tax_amount" decimal(12,2) NOT NULL,
  "tax_rate" decimal(5,2) NOT NULL DEFAULT '0.00',
  "total_amount" decimal(12,2) NOT NULL,
  "canceled_by" bigint DEFAULT NULL,
  "created_at" timestamp(6) NOT NULL,
  "created_by" bigint DEFAULT NULL,
  "customer_id" bigint NOT NULL,
  "expected_arrival_at" timestamp(6) DEFAULT NULL,
  "id" bigint GENERATED ALWAYS AS IDENTITY,
  "pending_expires_at" timestamp(6) DEFAULT NULL,
  "room_type_id" bigint NOT NULL,
  "updated_at" timestamp(6) DEFAULT NULL,
  "booking_reference" varchar(50) NOT NULL,
  "cancellation_reason" text,
  "room_preferences" text,
  "special_requests" text,
  "source" varchar(50) NOT NULL,
  "status" varchar(50) NOT NULL,
  PRIMARY KEY ("id"),
  CONSTRAINT "uk_reservations_booking_reference" UNIQUE ("booking_reference")
);

CREATE TABLE "reviews" (
  "rating" integer NOT NULL,
  "created_at" timestamp(6) NOT NULL,
  "customer_id" bigint NOT NULL,
  "id" bigint GENERATED ALWAYS AS IDENTITY,
  "reservation_id" bigint NOT NULL,
  "reviewed_at" timestamp(6) DEFAULT NULL,
  "reviewed_by" bigint DEFAULT NULL,
  "updated_at" timestamp(6) DEFAULT NULL,
  "comment" text,
  "status" varchar(50) NOT NULL DEFAULT 'PENDING',
  PRIMARY KEY ("id"),
  CONSTRAINT "uk_reviews_reservation_id" UNIQUE ("reservation_id")
);

CREATE TABLE "room_status_history" (
  "changed_by" bigint DEFAULT NULL,
  "created_at" timestamp(6) NOT NULL,
  "id" bigint GENERATED ALWAYS AS IDENTITY,
  "room_id" bigint NOT NULL,
  "reason" text,
  "new_status" varchar(50) NOT NULL,
  "previous_status" varchar(50) DEFAULT NULL,
  PRIMARY KEY ("id")
);

CREATE TABLE "room_type_facilities" (
  "facility_id" bigint NOT NULL,
  "room_type_id" bigint NOT NULL,
  PRIMARY KEY ("facility_id","room_type_id")
);

CREATE TABLE "room_type_images" (
  "display_order" integer NOT NULL DEFAULT '0',
  "is_primary" boolean NOT NULL DEFAULT false,
  "created_at" timestamp(6) NOT NULL,
  "id" bigint GENERATED ALWAYS AS IDENTITY,
  "room_type_id" bigint NOT NULL,
  "image_url" varchar(500) NOT NULL,
  "caption" varchar(255) DEFAULT NULL,
  PRIMARY KEY ("id")
);

CREATE TABLE "room_types" (
  "base_price" decimal(12,2) NOT NULL,
  "is_active" boolean NOT NULL DEFAULT true,
  "max_occupancy" integer NOT NULL,
  "room_size" decimal(8,2) DEFAULT NULL,
  "created_at" timestamp(6) NOT NULL,
  "id" bigint GENERATED ALWAYS AS IDENTITY,
  "updated_at" timestamp(6) DEFAULT NULL,
  "bed_type" varchar(100) DEFAULT NULL,
  "name" varchar(100) NOT NULL,
  "description" text,
  "category" varchar(50) NOT NULL,
  PRIMARY KEY ("id"),
  CONSTRAINT "uk_room_types_name" UNIQUE ("name")
);

CREATE TABLE "rooms" (
  "floor_number" integer DEFAULT NULL,
  "is_active" boolean NOT NULL DEFAULT true,
  "created_at" timestamp(6) NOT NULL,
  "id" bigint GENERATED ALWAYS AS IDENTITY,
  "room_type_id" bigint NOT NULL,
  "updated_at" timestamp(6) DEFAULT NULL,
  "room_number" varchar(30) NOT NULL,
  "notes" text,
  "status" varchar(50) NOT NULL DEFAULT 'READY',
  PRIMARY KEY ("id"),
  CONSTRAINT "uk_rooms_room_number" UNIQUE ("room_number")
);

CREATE TABLE "service_requests" (
  "assigned_to" bigint DEFAULT NULL,
  "created_at" timestamp(6) NOT NULL,
  "customer_id" bigint NOT NULL,
  "id" bigint GENERATED ALWAYS AS IDENTITY,
  "reservation_id" bigint DEFAULT NULL,
  "resolved_at" timestamp(6) DEFAULT NULL,
  "updated_at" timestamp(6) DEFAULT NULL,
  "category" varchar(100) NOT NULL,
  "title" varchar(200) NOT NULL,
  "description" text,
  "resolution_notes" text,
  "status" varchar(50) NOT NULL DEFAULT 'REQUESTED',
  PRIMARY KEY ("id")
);

CREATE TABLE "stays" (
  "actual_check_in" timestamp(6) DEFAULT NULL,
  "actual_check_out" timestamp(6) DEFAULT NULL,
  "checked_in_by" bigint DEFAULT NULL,
  "checked_out_by" bigint DEFAULT NULL,
  "created_at" timestamp(6) NOT NULL,
  "id" bigint GENERATED ALWAYS AS IDENTITY,
  "reservation_id" bigint NOT NULL,
  "room_id" bigint NOT NULL,
  "updated_at" timestamp(6) DEFAULT NULL,
  "notes" text,
  PRIMARY KEY ("id"),
  CONSTRAINT "uk_stays_reservation_id" UNIQUE ("reservation_id")
);

CREATE TABLE "system_settings" (
  "is_public" boolean NOT NULL DEFAULT false,
  "created_at" timestamp(6) NOT NULL,
  "id" bigint GENERATED ALWAYS AS IDENTITY,
  "updated_at" timestamp(6) DEFAULT NULL,
  "updated_by" bigint DEFAULT NULL,
  "category" varchar(50) DEFAULT NULL,
  "setting_key" varchar(100) NOT NULL,
  "description" text,
  "setting_value" jsonb NOT NULL,
  PRIMARY KEY ("id"),
  CONSTRAINT "uk_system_settings_setting_key" UNIQUE ("setting_key")
);

CREATE TABLE "telegram_notifications" (
  "retry_count" integer NOT NULL DEFAULT '0',
  "chat_id" bigint NOT NULL,
  "created_at" timestamp(6) NOT NULL,
  "id" bigint GENERATED ALWAYS AS IDENTITY,
  "notification_id" bigint NOT NULL,
  "sent_at" timestamp(6) DEFAULT NULL,
  "telegram_message_id" bigint DEFAULT NULL,
  "updated_at" timestamp(6) DEFAULT NULL,
  "error_message" text,
  "delivery_status" varchar(50) NOT NULL DEFAULT 'PENDING',
  PRIMARY KEY ("id")
);

CREATE TABLE "users" (
  "email_verified" boolean NOT NULL,
  "is_active" boolean NOT NULL DEFAULT true,
  "telegram_notifications_enabled" boolean NOT NULL,
  "created_at" timestamp(6) NOT NULL,
  "created_by" bigint DEFAULT NULL,
  "id" bigint GENERATED ALWAYS AS IDENTITY,
  "telegram_chat_id" bigint DEFAULT NULL,
  "telegram_connected_at" timestamp(6) DEFAULT NULL,
  "updated_at" timestamp(6) DEFAULT NULL,
  "phone" varchar(30) DEFAULT NULL,
  "email" varchar(150) NOT NULL,
  "full_name" varchar(150) NOT NULL,
  "profile_image" varchar(500) DEFAULT NULL,
  "password_hash" varchar(255) NOT NULL,
  "role" varchar(50) NOT NULL,
  "staff_duty" varchar(50) DEFAULT NULL,
  PRIMARY KEY ("id"),
  CONSTRAINT "uk_users_email" UNIQUE ("email"),
  CONSTRAINT "uk_users_telegram_chat_id" UNIQUE ("telegram_chat_id")
);

CREATE INDEX "idx_additional_charges_reservation_created" ON "additional_charges" ("reservation_id","created_at");
CREATE INDEX "FKd78cmy4mnuwavohawot2iji2" ON "additional_charges" ("charged_by");
CREATE INDEX "idx_audit_logs_actor_created" ON "audit_logs" ("actor_id","created_at");
CREATE INDEX "idx_audit_logs_entity" ON "audit_logs" ("entity_type","entity_id");
CREATE INDEX "FKg1gjeal9es3r3ix0f13xd9f30" ON "cleaning_tasks" ("assigned_to");
CREATE INDEX "FK7it80bi8nkjwcvvscd1fc37ai" ON "cleaning_tasks" ("completed_by");
CREATE INDEX "FK8wajp3tx7r3jponj0puu889wd" ON "cleaning_tasks" ("created_by");
CREATE INDEX "FKbkwqk07cdjxmpdddb15wgt758" ON "cleaning_tasks" ("room_id");
CREATE INDEX "FKl3oviy63ax1ipdw03hm0hnm2j" ON "cleaning_tasks" ("started_by");
CREATE INDEX "FKqd27lpx0ucnuyf0arh4ow0axl" ON "email_outbox" ("user_id");
CREATE INDEX "FKi1c4mmamlb8keqt74k4lrtwhc" ON "email_verification_tokens" ("user_id");
CREATE INDEX "FKcq3n9v7nj7ufcm8i6x3cgcapt" ON "hotel_facilities" ("hotel_id");
CREATE INDEX "FK5v3mqnwlb6qnpvs81bkalkqpj" ON "hotel_images" ("hotel_id");
CREATE INDEX "FK8kr9xm6v082fhbx63b2qnoham" ON "maintenance_records" ("assigned_to");
CREATE INDEX "FK557i2sg2lhj32u3grcb9yahyf" ON "maintenance_records" ("reported_by");
CREATE INDEX "FKohdqjru5ettvutt2glbbinstp" ON "maintenance_records" ("room_id");
CREATE INDEX "idx_notifications_user_read_created" ON "notifications" ("user_id","is_read","created_at");
CREATE INDEX "FKk3ndxg5xp6v7wd4gjyusp15gq" ON "password_reset_tokens" ("user_id");
CREATE INDEX "idx_payments_reservation_status" ON "payments" ("reservation_id","payment_status");
CREATE INDEX "FKa6nye1mj985yt9mg3umq45fnq" ON "payments" ("recorded_by");
CREATE INDEX "FKo8mhcr0oovd4urrml4mg0qgwq" ON "payments" ("verified_by");
CREATE INDEX "FK1lih5y2npsf8u5o3vhdb9y0os" ON "refresh_tokens" ("user_id");
CREATE INDEX "FKpt9ic0j1y6xwlej99wnynvnpy" ON "refunds" ("payment_id");
CREATE INDEX "FK1normc5g6it6fpqbrklfxmert" ON "refunds" ("requested_by");
CREATE INDEX "FKooen28cv2rupu82lwbhjh77ym" ON "refunds" ("reservation_id");
CREATE INDEX "FKblef3sfd8d363bf59cpk53he8" ON "refunds" ("reviewed_by");
CREATE INDEX "FKbqrcqe8m2swnx81tbgqwjh4c" ON "reservation_guests" ("reservation_id");
CREATE INDEX "idx_reservation_status_history_reservation_created" ON "reservation_status_history" ("reservation_id","created_at");
CREATE INDEX "idx_reservation_status_history_changed_by_created" ON "reservation_status_history" ("changed_by","created_at");
CREATE INDEX "idx_reservations_room_dates" ON "reservations" ("room_type_id","check_in_date","check_out_date");
CREATE INDEX "idx_reservations_customer_created" ON "reservations" ("customer_id","created_at");
CREATE INDEX "idx_reservations_status_expiry" ON "reservations" ("status","pending_expires_at");
CREATE INDEX "FKgg3gpgt4b7pfxw51y7p7f6d6v" ON "reservations" ("canceled_by");
CREATE INDEX "FKi11g8n7j11j7p6rfhhvgk7cbr" ON "reservations" ("created_by");
CREATE INDEX "idx_reviews_status_created" ON "reviews" ("status","created_at");
CREATE INDEX "idx_reviews_customer" ON "reviews" ("customer_id");
CREATE INDEX "FK7k2jqjfeof9hvds3j5b7rk53b" ON "reviews" ("reviewed_by");
CREATE INDEX "FK66djd19lwrofo8mbtmx2hkycm" ON "room_status_history" ("changed_by");
CREATE INDEX "FK4jgl493354xbrssqasi8e91x2" ON "room_status_history" ("room_id");
CREATE INDEX "FKhegiykepjecgokfw7rwqjlhnj" ON "room_type_facilities" ("room_type_id");
CREATE INDEX "FKmw5uodvci9hlcamwwkxg7mhvk" ON "room_type_images" ("room_type_id");
CREATE INDEX "FKh9m2n1paq5hmd3u0klfl7wsfv" ON "rooms" ("room_type_id");
CREATE INDEX "FKi1uym5n84hcjyvsogdosak7dk" ON "service_requests" ("assigned_to");
CREATE INDEX "FK8b99qxwylh17iqr0gqnweoiqw" ON "service_requests" ("customer_id");
CREATE INDEX "FKbht1stl1ly9ggxebsyh5ptsub" ON "service_requests" ("reservation_id");
CREATE INDEX "FKj9uvan1wu4v841o72pbrircnn" ON "stays" ("checked_in_by");
CREATE INDEX "FKepu0uokwfud7lmel1m7s5rx7m" ON "stays" ("checked_out_by");
CREATE INDEX "FKlce89s1hymcut8ik43wty9ymu" ON "stays" ("room_id");
CREATE INDEX "FKda4dsfh0rkqhmq0bo7plxiqm3" ON "system_settings" ("updated_by");
CREATE INDEX "idx_telegram_notifications_delivery_status_created" ON "telegram_notifications" ("delivery_status","created_at");
CREATE INDEX "idx_telegram_notifications_chat_created" ON "telegram_notifications" ("chat_id","created_at");
CREATE INDEX "FKpf0y1uoq0aski0hsl836gqxou" ON "telegram_notifications" ("notification_id");
CREATE INDEX "FKibk1e3kaxy5sfyeekp8hbhnim" ON "users" ("created_by");

ALTER TABLE "additional_charges" ADD CONSTRAINT "FKd78cmy4mnuwavohawot2iji2" FOREIGN KEY ("charged_by") REFERENCES "users" ("id");
ALTER TABLE "additional_charges" ADD CONSTRAINT "FKnfxlpiwtgy2ewwmpf52a05ymv" FOREIGN KEY ("reservation_id") REFERENCES "reservations" ("id");
ALTER TABLE "audit_logs" ADD CONSTRAINT "FKf2uqqjmo7gvd8fq7ac81fgc0m" FOREIGN KEY ("actor_id") REFERENCES "users" ("id");
ALTER TABLE "cleaning_tasks" ADD CONSTRAINT "FK7it80bi8nkjwcvvscd1fc37ai" FOREIGN KEY ("completed_by") REFERENCES "users" ("id");
ALTER TABLE "cleaning_tasks" ADD CONSTRAINT "FK8wajp3tx7r3jponj0puu889wd" FOREIGN KEY ("created_by") REFERENCES "users" ("id");
ALTER TABLE "cleaning_tasks" ADD CONSTRAINT "FKbkwqk07cdjxmpdddb15wgt758" FOREIGN KEY ("room_id") REFERENCES "rooms" ("id");
ALTER TABLE "cleaning_tasks" ADD CONSTRAINT "FKg1gjeal9es3r3ix0f13xd9f30" FOREIGN KEY ("assigned_to") REFERENCES "users" ("id");
ALTER TABLE "cleaning_tasks" ADD CONSTRAINT "FKl3oviy63ax1ipdw03hm0hnm2j" FOREIGN KEY ("started_by") REFERENCES "users" ("id");
ALTER TABLE "email_outbox" ADD CONSTRAINT "FKqd27lpx0ucnuyf0arh4ow0axl" FOREIGN KEY ("user_id") REFERENCES "users" ("id");
ALTER TABLE "email_verification_tokens" ADD CONSTRAINT "FKi1c4mmamlb8keqt74k4lrtwhc" FOREIGN KEY ("user_id") REFERENCES "users" ("id");
ALTER TABLE "guests" ADD CONSTRAINT "FKfek4t9wt70eakloorogaopg97" FOREIGN KEY ("user_id") REFERENCES "users" ("id");
ALTER TABLE "hotel_facilities" ADD CONSTRAINT "FKcq3n9v7nj7ufcm8i6x3cgcapt" FOREIGN KEY ("hotel_id") REFERENCES "hotel_profile" ("id");
ALTER TABLE "hotel_facilities" ADD CONSTRAINT "FKra67filiabora1e7342lklnf2" FOREIGN KEY ("facility_id") REFERENCES "facilities" ("id");
ALTER TABLE "hotel_images" ADD CONSTRAINT "FK5v3mqnwlb6qnpvs81bkalkqpj" FOREIGN KEY ("hotel_id") REFERENCES "hotel_profile" ("id");
ALTER TABLE "maintenance_records" ADD CONSTRAINT "FK557i2sg2lhj32u3grcb9yahyf" FOREIGN KEY ("reported_by") REFERENCES "users" ("id");
ALTER TABLE "maintenance_records" ADD CONSTRAINT "FK8kr9xm6v082fhbx63b2qnoham" FOREIGN KEY ("assigned_to") REFERENCES "users" ("id");
ALTER TABLE "maintenance_records" ADD CONSTRAINT "FKohdqjru5ettvutt2glbbinstp" FOREIGN KEY ("room_id") REFERENCES "rooms" ("id");
ALTER TABLE "notifications" ADD CONSTRAINT "FK9y21adhxn0ayjhfocscqox7bh" FOREIGN KEY ("user_id") REFERENCES "users" ("id");
ALTER TABLE "password_reset_tokens" ADD CONSTRAINT "FKk3ndxg5xp6v7wd4gjyusp15gq" FOREIGN KEY ("user_id") REFERENCES "users" ("id");
ALTER TABLE "payments" ADD CONSTRAINT "FKa6nye1mj985yt9mg3umq45fnq" FOREIGN KEY ("recorded_by") REFERENCES "users" ("id");
ALTER TABLE "payments" ADD CONSTRAINT "FKo8mhcr0oovd4urrml4mg0qgwq" FOREIGN KEY ("verified_by") REFERENCES "users" ("id");
ALTER TABLE "payments" ADD CONSTRAINT "FKp8yh4sjt3u0g6aru1oxfh3o14" FOREIGN KEY ("reservation_id") REFERENCES "reservations" ("id");
ALTER TABLE "refresh_tokens" ADD CONSTRAINT "FK1lih5y2npsf8u5o3vhdb9y0os" FOREIGN KEY ("user_id") REFERENCES "users" ("id");
ALTER TABLE "refunds" ADD CONSTRAINT "FK1normc5g6it6fpqbrklfxmert" FOREIGN KEY ("requested_by") REFERENCES "users" ("id");
ALTER TABLE "refunds" ADD CONSTRAINT "FKblef3sfd8d363bf59cpk53he8" FOREIGN KEY ("reviewed_by") REFERENCES "users" ("id");
ALTER TABLE "refunds" ADD CONSTRAINT "FKooen28cv2rupu82lwbhjh77ym" FOREIGN KEY ("reservation_id") REFERENCES "reservations" ("id");
ALTER TABLE "refunds" ADD CONSTRAINT "FKpt9ic0j1y6xwlej99wnynvnpy" FOREIGN KEY ("payment_id") REFERENCES "payments" ("id");
ALTER TABLE "reservation_guests" ADD CONSTRAINT "FKbqrcqe8m2swnx81tbgqwjh4c" FOREIGN KEY ("reservation_id") REFERENCES "reservations" ("id");
ALTER TABLE "reservation_guests" ADD CONSTRAINT "FKbqswdugurtdepc8pk7gybduao" FOREIGN KEY ("guest_id") REFERENCES "guests" ("id");
ALTER TABLE "reservation_status_history" ADD CONSTRAINT "FKh3j8f4wfm7nv0xy9hbvtomvdq" FOREIGN KEY ("reservation_id") REFERENCES "reservations" ("id");
ALTER TABLE "reservation_status_history" ADD CONSTRAINT "FKsycttb9a3824klo3osgp9rt2h" FOREIGN KEY ("changed_by") REFERENCES "users" ("id");
ALTER TABLE "reservations" ADD CONSTRAINT "FK9n2g1ud6kq2b5r4t3mwj6j05b" FOREIGN KEY ("room_type_id") REFERENCES "room_types" ("id");
ALTER TABLE "reservations" ADD CONSTRAINT "FKcmkyuub3ieebwbnrvh5710ply" FOREIGN KEY ("customer_id") REFERENCES "users" ("id");
ALTER TABLE "reservations" ADD CONSTRAINT "FKgg3gpgt4b7pfxw51y7p7f6d6v" FOREIGN KEY ("canceled_by") REFERENCES "users" ("id");
ALTER TABLE "reservations" ADD CONSTRAINT "FKi11g8n7j11j7p6rfhhvgk7cbr" FOREIGN KEY ("created_by") REFERENCES "users" ("id");
ALTER TABLE "reviews" ADD CONSTRAINT "FK4mjgyh1vc99vaf9l18j2ejc89" FOREIGN KEY ("reservation_id") REFERENCES "reservations" ("id");
ALTER TABLE "reviews" ADD CONSTRAINT "FK7k2jqjfeof9hvds3j5b7rk53b" FOREIGN KEY ("reviewed_by") REFERENCES "users" ("id");
ALTER TABLE "reviews" ADD CONSTRAINT "FKkquncb1glvrldaui8v52xfd5q" FOREIGN KEY ("customer_id") REFERENCES "users" ("id");
ALTER TABLE "room_status_history" ADD CONSTRAINT "FK4jgl493354xbrssqasi8e91x2" FOREIGN KEY ("room_id") REFERENCES "rooms" ("id");
ALTER TABLE "room_status_history" ADD CONSTRAINT "FK66djd19lwrofo8mbtmx2hkycm" FOREIGN KEY ("changed_by") REFERENCES "users" ("id");
ALTER TABLE "room_type_facilities" ADD CONSTRAINT "FK3x6quqddcy358kvmjjc9d53vx" FOREIGN KEY ("facility_id") REFERENCES "facilities" ("id");
ALTER TABLE "room_type_facilities" ADD CONSTRAINT "FKhegiykepjecgokfw7rwqjlhnj" FOREIGN KEY ("room_type_id") REFERENCES "room_types" ("id");
ALTER TABLE "room_type_images" ADD CONSTRAINT "FKmw5uodvci9hlcamwwkxg7mhvk" FOREIGN KEY ("room_type_id") REFERENCES "room_types" ("id");
ALTER TABLE "rooms" ADD CONSTRAINT "FKh9m2n1paq5hmd3u0klfl7wsfv" FOREIGN KEY ("room_type_id") REFERENCES "room_types" ("id");
ALTER TABLE "service_requests" ADD CONSTRAINT "FK8b99qxwylh17iqr0gqnweoiqw" FOREIGN KEY ("customer_id") REFERENCES "users" ("id");
ALTER TABLE "service_requests" ADD CONSTRAINT "FKbht1stl1ly9ggxebsyh5ptsub" FOREIGN KEY ("reservation_id") REFERENCES "reservations" ("id");
ALTER TABLE "service_requests" ADD CONSTRAINT "FKi1uym5n84hcjyvsogdosak7dk" FOREIGN KEY ("assigned_to") REFERENCES "users" ("id");
ALTER TABLE "stays" ADD CONSTRAINT "FK74xu12pcnss76x46i3v9dtfhb" FOREIGN KEY ("reservation_id") REFERENCES "reservations" ("id");
ALTER TABLE "stays" ADD CONSTRAINT "FKepu0uokwfud7lmel1m7s5rx7m" FOREIGN KEY ("checked_out_by") REFERENCES "users" ("id");
ALTER TABLE "stays" ADD CONSTRAINT "FKj9uvan1wu4v841o72pbrircnn" FOREIGN KEY ("checked_in_by") REFERENCES "users" ("id");
ALTER TABLE "stays" ADD CONSTRAINT "FKlce89s1hymcut8ik43wty9ymu" FOREIGN KEY ("room_id") REFERENCES "rooms" ("id");
ALTER TABLE "system_settings" ADD CONSTRAINT "FKda4dsfh0rkqhmq0bo7plxiqm3" FOREIGN KEY ("updated_by") REFERENCES "users" ("id");
ALTER TABLE "telegram_notifications" ADD CONSTRAINT "FKpf0y1uoq0aski0hsl836gqxou" FOREIGN KEY ("notification_id") REFERENCES "notifications" ("id");
ALTER TABLE "users" ADD CONSTRAINT "FKibk1e3kaxy5sfyeekp8hbhnim" FOREIGN KEY ("created_by") REFERENCES "users" ("id");
