# Room Management — Code Review

Branch: `feat/room_type_management` · Base: `dev` @ `8539957` · Local merge: `aa1cfd7`
Scope: room types, physical rooms, status management, inventory, facilities catalog, API docs.
Verification: `./mvnw -o test` → **81/81 pass**; Flyway `V1` matches `dev`, change delivered as `V2`.

## Verdict

Strong, production-leaning implementation that satisfies every acceptance criterion. The main
non-code risk is delivery hygiene (uncommitted/unpushed), followed by a few hardening items
(concurrency, N+1, DB-level checks).

**Overall: 8.3 / 10**

| Area | Score | Summary |
|---|---|---|
| Requirement coverage | 9.0 | All acceptance criteria; sanctioned deactivation approach; BE-05/08/10 correctly deferred |
| API design & consistency | 9.0 | Uniform `ApiResponse`/`PageResponse`, correct status codes, OpenAPI bearer |
| Security & authz | 8.5 | Method security, duty-based status rules, actor tracking |
| Business logic | 8.5 | Valid state machine, READY-before-OCCUPIED, inactive-aware inventory |
| Data integrity | 7.5 | Unique keys + FKs + guards; no optimistic locking / DB check on room size |
| Validation & errors | 8.5 | Clear 400/409 semantics; `imageUrl` not URL-validated; no size cap |
| Testing | 8.5 | 81 tests incl. H2 integration + auth flows; no live MySQL/JWT smoke |
| Docs | 9.0 | `docs/room-api.md` is usable by frontend and integrators |
| Delivery/process | 6.0 | Uncommitted, unpushed, no PR, no live end-to-end run |

## Strengths

- **Authorization is layered correctly:** class-level staff+admin reads on `RoomController`, admin-only
  writes on `RoomTypeController` / `RoomController` / `FacilityController`, and duty-specific status
  permissions enforced inside `RoomServiceImpl` (transition ∩ duty).
- **Operational rules encoded:** `READY` is the only entry to `OCCUPIED`; same-status and invalid
  transitions return `409`; inactive rooms cannot change status; occupied rooms cannot be deactivated;
  room types with active rooms cannot be deactivated.
- **Inventory semantics are right:** totals are always over all rooms; `bookableRooms` excludes inactive
  rooms and is `0` for inactive types; the `status` filter narrows returned types without corrupting totals.
- **Auditability:** status history records the acting user, not just the change.
- **Consistency:** every response uses the common envelope; paging is uniform.
- **Documentation:** `docs/room-api.md` documents roles, duty matrix, transitions, inventory semantics,
  and the explicit BE-05 date-overlap boundary.
- **Tests:** controller slices, service unit tests, H2 integration tests, and security integration tests
  all present; fixtures avoid trivial values.

## Findings (by risk)

1. **Uncommitted/unpushed work (High, process).** ~29 changed/untracked files and 4 unpushed commits.
   Commit in logical groups, push the branch, open the PR.
2. **No optimistic locking (Medium-high, correctness).** Concurrent status/active updates can race.
   Add `@Version` to `Room` (and `RoomType`), map `OptimisticLockException` → `409`.
3. **N+1 queries (Medium, performance).** Room-type list loads facilities/images lazily; inventory may
   issue per-type aggregate queries. Use fetch joins/projections or a single grouped aggregate query.
4. **Validation gaps (Low-medium).** `imageUrl` is not validated as a URL; room size has a minimum (9 m²)
   but no upper cap. Consider `@URL`-style validation and `@DecimalMax`.
5. **No DB-level size check (Low).** Enforcement is DTO-only; add `CHECK (room_size IS NULL OR room_size >= 9)`
   in a follow-up migration if data can be written outside the API.
6. **Read exposure (Decision).** All reads require a token. If the customer site needs anonymous room-type
   listing, that is a product/security decision to make explicitly.
7. **Verification depth (Medium, process).** No live MySQL + real-JWT smoke run of room endpoints;
   covered by slice/integration tests only.

## Intentional decisions (not defects)

- **Deactivation, not deletion:** no hard `DELETE` for room types/rooms/facilities; matches the spec's
  "approved deactivation approach" and protects referential integrity.
- **No date-overlap/availability calc:** explicitly BE-05's responsibility.
- **Auth-only reads:** documented in `docs/room-api.md` §9.

## Merge readiness

- 0 commits behind `origin/dev`; merge commit resolved the only prior conflict (`OpenApiConfig`).
- Flyway net change vs `dev` is `V2` only; `V1` is byte-identical to `dev` (no checksum conflict).
- **Blocker:** none in code — only commit, push, and PR remain.

## Recommended next actions

1. Commit in groups: RBAC/duty, inventory/guards, facility API + docs, Flyway V2; push; open PR into `dev`.
2. Add optimistic locking (R2) and fix N+1s (R3) in a follow-up.
3. Add live MySQL/JWT smoke test; optionally a DB `CHECK` for room size.
4. Decide public-read policy (R6) with product/frontend.
