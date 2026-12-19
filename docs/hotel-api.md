# Hotel Profile & Public Information APIs (Issue #4)

Base path: `/api/v1/hotel`

## Public (no auth)

- `GET /public` — public hotel profile (name, description, address/location, contact, check-in/out, policies, logo, active facilities, images).
- `GET /public/facilities` — active hotel facilities/amenities.
- `GET /public/policies` — public profile including policy fields.
- `GET /public/images` — hotel images.

## Admin (`ADMIN` / `SUPER_ADMIN`)

- `GET /admin/profile` — full hotel profile (includes tax rate and timestamps).
- `PUT /admin/profile` — update profile.
  ```json
  {
    "hotelName": "Riverside Hotel",
    "description": "...",
    "address": "123 River Rd",
    "city": "Phnom Penh",
    "country": "Cambodia",
    "phone": "+85512345678",
    "email": "info@example.com",
    "website": "https://example.com",
    "checkInTime": "14:00:00",
    "checkOutTime": "12:00:00",
    "taxRate": 10.00,
    "cancellationPolicy": "...",
    "paymentPolicy": "...",
    "otherPolicies": "...",
    "logoUrl": "https://example.com/logo.png"
  }
  ```
- `PUT /admin/facilities` — replace hotel facilities by IDs (active facilities only).
  ```json
  { "facilityIds": [1, 2] }
  ```
- `POST /admin/images` — add image by URL reference.
  ```json
  { "imageUrl": "https://cdn.example.com/hotel.jpg", "caption": "Front", "displayOrder": 0, "primary": true }
  ```
- `POST /admin/images/upload` — upload image file (multipart/form-data, Cloudflare R2). Fields: `file` (required, jpg/png/webp, max `R2_MAX_FILE_SIZE`), `caption`, `displayOrder`, `primary`.
- `PUT /admin/images/{imageId}` — update image reference.
- `DELETE /admin/images/{imageId}` — delete image reference (also deletes R2 object when URL matches configured public base).

## Notes

- Hotel profile is a singleton (`hotel_profile.singleton_key=1`); seeded by migration.
- Public reads do not require auth; admin writes require `ADMIN`/`SUPER_ADMIN`.
- Image URLs must be `http/https`. Uploads require R2 env config (`R2_*`); missing config returns service-unavailable.
- Admin profile/facility/image changes are recorded in `audit_logs`.
