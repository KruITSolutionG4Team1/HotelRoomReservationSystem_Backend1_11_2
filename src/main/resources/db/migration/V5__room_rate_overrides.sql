CREATE TABLE `room_rate_overrides` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `room_type_id` bigint NOT NULL,
  `rate_date` date NOT NULL,
  `nightly_rate` decimal(12,2) NOT NULL,
  `created_at` datetime(6) NOT NULL,
  `updated_at` datetime(6) DEFAULT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_room_rate_overrides_room_type_date` (`room_type_id`,`rate_date`),
  KEY `idx_room_rate_overrides_date` (`rate_date`),
  CONSTRAINT `fk_room_rate_overrides_room_type` FOREIGN KEY (`room_type_id`) REFERENCES `room_types` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
