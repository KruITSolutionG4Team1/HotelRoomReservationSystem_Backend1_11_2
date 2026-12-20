INSERT INTO hotel_profile (singleton_key, hotel_name, tax_rate, created_at, updated_at)
SELECT 1, 'Hotel', 12.00, UTC_TIMESTAMP(6), UTC_TIMESTAMP(6)
WHERE NOT EXISTS (SELECT 1 FROM hotel_profile WHERE singleton_key = 1);
