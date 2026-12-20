INSERT INTO hotel_profile (singleton_key, hotel_name, tax_rate, created_at, updated_at)
SELECT 1, 'Hotel', 12.00, (NOW() AT TIME ZONE 'UTC'), (NOW() AT TIME ZONE 'UTC')
WHERE NOT EXISTS (SELECT 1 FROM hotel_profile WHERE singleton_key = 1);
