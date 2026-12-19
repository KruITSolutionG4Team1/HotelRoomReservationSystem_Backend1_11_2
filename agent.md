# Agent Notes — Hotel Profile & Public Information APIs (Issue #4)

## Current State
- Repo: `KruITSolutionG4Team1/HotelRoomReservationSystem_Backend1_11_2` (`/Users/cherry/Desktop/hotel_reservation_system`).
- `origin/dev` / local `dev`: `053adf4` (`feat(customer): complete issue 7 self-service APIs`).
- Current local branch: `feat/hotel-profile-public-info-issue-4` (created for issue #4 from `dev`).
- Issue #4 implementation is committed locally (`7de56d8 feat(hotel): add public and admin hotel profile APIs`), not pushed, no PR opened.
- `agent.md` update is the only intended follow-up change on this branch.

## Delivered Scope (Issue #4)
- Public hotel profile API (no auth): returns hotel name/description, address/location, contact phone/email/website, check-in/out times, policies, active facilities/amenities, logo, and images.
- Public endpoints also expose facilities/images/policies as dedicated reads for frontend consumption.
- Admin hotel profile API (`ADMIN`/`SUPER_ADMIN`): view and update singleton hotel profile fields (name, description, address/contact, check-in/out, tax rate, policies, logo URL).
- Hotel facilities/amenities management: admin can replace the hotel’s facility set by facility IDs; only existing active facilities are accepted; structure stays flexible via existing `facilities` catalog.
- Hotel image management: admin add/update/delete hotel image references (URL, caption, display order, primary). URLs validated as http/https; no private storage credentials/paths exposed.
- Singleton profile: service reads/creates the single `hotel_profile` row (`singleton_key=1`); no multi-hotel support.

## Implemented API Contract
Base path: `/api/v1/hotel`

Public (permitAll):
- `GET /public` — full public hotel profile.
- `GET /public/facilities` — active hotel facilities/amenities.
- `GET /public/policies` — public profile including policy fields.
- `GET /public/images` — hotel images.

Admin (`@PreAuthorize("hasAnyRole('ADMIN','SUPER_ADMIN')")`):
- `GET /admin/profile`
- `PUT /admin/profile` — body `UpdateHotelRequest` (`hotelName` required; other profile/contact/policy/logo fields optional).
- `PUT /admin/facilities` — body `{ "facilityIds": [1,2] }`.
- `POST /admin/images` — body `HotelImageRequest` (`imageUrl` required, `caption`, `displayOrder`, `primary`).
- `PUT /admin/images/{imageId}` — body `HotelImageRequest`.
- `DELETE /admin/images/{imageId}`.

## Access Control / Validation
- Public GET `/api/v1/hotel/public/**` is permitAll in `SecurityConfig`; admin routes require ADMIN/SUPER_ADMIN.
- Unauthorized/forbidden access is rejected by existing Spring Security handlers.
- Image/logo URLs must be valid http/https URLs (validated server-side).
- Hotel profile is singleton (`hotel_profile.singleton_key` unique); service ensures one record.

## Key Files
- Controller: `src/main/java/com/hotel/hotel_reservation_system/controller/HotelController.java`
- Service: `src/main/java/com/hotel/hotel_reservation_system/service/HotelService.java`, `service/impl/HotelServiceImpl.java`
- Mapper/DTOs: `mapper/HotelMapper.java`, `dto/request/hotel/*`, `dto/response/hotel/*`
- Security: `src/main/java/com/hotel/hotel_reservation_system/config/SecurityConfig.java`
- Tests: `src/test/java/com/hotel/hotel_reservation_system/controller/HotelControllerTest.java`, `src/test/java/com/hotel/hotel_reservation_system/controller/SecurityIntegrationTest.java`

## Verification
- `./mvnw -o -q -Dtest=HotelControllerTest,FacilityControllerTest,SecurityIntegrationTest test` passed (HotelControllerTest 10, FacilityControllerTest 7, SecurityIntegrationTest 25).
- `./mvnw -o -q test` passed: 212 tests, 0 failures, 0 errors, 0 skipped.
- No manual live MySQL/server smoke test run.

## Pending Before Merge / Production
- Push `feat/hotel-profile-public-info-issue-4` and open PR into `dev` only when explicitly requested.
- Confirm frontend field naming/contract matches these DTOs.
- Decide image storage strategy (external URLs now supported; file upload/storage not implemented).
