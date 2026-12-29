# Issue 12 — Run Instructions & Configuration Audit

Run instructions and configuration readiness for the StayZen backend, produced as part of issue #12 (Security, Super Admin, Reports & API Documentation).

## 1. Prerequisites

- JDK 21 (`java -version`)
- Docker (required for the PostgreSQL test containers used by the integration test suite; also the recommended way to run PostgreSQL locally)
- Git

Maven is not required — use the included wrapper (`./mvnw`).

## 2. Configuration

Configuration comes from environment variables with defaults in `src/main/resources/application.properties`. The committed `.env.example` lists every variable; copy it to `.env` (which is git-ignored) and fill in real values.

```bash
cp .env.example .env
# edit .env, then generate a JWT secret:
openssl rand -base64 64
```

### Required (no default — app fails to start without them)

| Variable | Purpose |
| --- | --- |
| `SPRING_DATASOURCE_URL` | PostgreSQL JDBC URL, e.g. `jdbc:postgresql://localhost:5432/hotel_reservation` |
| `SPRING_DATASOURCE_USERNAME` | Database user |
| `SPRING_DATASOURCE_PASSWORD` | Database password |
| `APP_JWT_SECRET` | Base64 secret, at least 32 bytes decoded. Never commit the real value |

### Optional (defaults apply)

| Group | Variables | Default behaviour |
| --- | --- | --- |
| Server | `SERVER_PORT` / `PORT` | `8080` |
| JWT lifetimes | `APP_JWT_ACCESS_EXPIRATION_MS`, `APP_JWT_REFRESH_EXPIRATION_MS` | 15 min / 7 days |
| Auth | `APP_AUTH_*`, `APP_AUTH_RATE_LIMIT_*`, `APP_AUTH_OTP_*` | see `application.properties` |
| Payments | `APP_PAYMENT_*` | simulation mode `APPROVE`, max amount `1000000.00` |
| Mailgun email | `MAILGUN_ENABLED`, `MAILGUN_API_KEY`, `MAILGUN_DOMAIN`, `MAILGUN_FROM` | disabled; email operations no-op until enabled |
| CORS | `APP_CORS_ALLOWED_ORIGINS` | `http://localhost:3000` |
| File storage | `R2_*` | empty; R2 uploads unavailable until configured |
| Frontend links | `APP_FRONTEND_BASE_URL` | `http://localhost:3000` |
| API docs | `SPRINGDOC_API_DOCS_ENABLED`, `SPRINGDOC_SWAGGER_UI_ENABLED` | enabled outside the `prod` profile |

### Profiles

- `dev` — SQL logging, debug logging, detailed error messages.
- `prod` — hides error messages and **disables Swagger UI / OpenAPI JSON** (`springdoc.*.enabled=false` in `application-prod.properties`).

### Secrets handling (audit result)

- `.env` is git-ignored (`.gitignore` covers `.env`, `.env.*`, with `!.env.example` exception); only `.env.example` (placeholders) is tracked.
- No secret values are committed: verify with `git ls-files | grep -x '.env'` (must print nothing).
- The system-settings API reports only `enabled`/`configured` flags for Mailgun and payment configuration — API keys and secrets are never serialized.
- Sensitive system-setting keys (`password`, `secret`, `token`, `api-key`, `credential`, `private`) are rejected by `PUT /api/v1/system-settings/{key}`.

## 3. Running locally

```bash
# start PostgreSQL (example)
docker run -d --name stayzen-pg -p 5432:5432 \
  -e POSTGRES_DB=hotel_reservation -e POSTGRES_USER=stayzen_user -e POSTGRES_PASSWORD=dev \
  postgres:17

# copy and edit .env as above, then either:
./run-dev.sh                    # sources .env and runs ./mvnw spring-boot:run
# or manually:
set -a; source .env; set +a; ./mvnw spring-boot:run
```

Flyway migrations run automatically at startup (`spring.flyway.enabled=true`, `ddl-auto=validate`).

Production run: activate the `prod` profile (`SPRING_PROFILES_ACTIVE=prod`) with the required datasource and JWT variables set.

## 4. Running tests

```bash
./mvnw test            # full suite (requires Docker for Testcontainers)
./mvnw -o test         # offline mode once dependencies are cached
```

- Integration tests use Testcontainers (`postgres:17`); Docker must be running. Tests are skipped automatically when Docker is unavailable (`@Testcontainers(disabledWithoutDocker = true)`).
- A lightweight H2 profile (`src/test/resources/application.properties`) backs the non-container tests.
- Expected suite size after issue #12: 373 tests, all green.

## 5. API documentation

- Swagger UI: `http://localhost:8080/swagger-ui.html`
- OpenAPI JSON: `http://localhost:8080/v3/api-docs`
- Both are enabled by default outside `prod` and can be toggled with `SPRINGDOC_API_DOCS_ENABLED` / `SPRINGDOC_SWAGGER_UI_ENABLED`.
- Endpoints are grouped with `@Tag` (Audit Logs, Reports, System Settings, Staff Management, …) and annotated with `@Operation` summaries; access requirements are stated in the descriptions.
- `AccessControlMatrixIntegrationTest.openApiDocumentationIncludesIssueEndpoints` asserts the issue-12 paths are present in the OpenAPI document.

## 6. Issue-12 endpoint summary

| Area | Endpoints | Access |
| --- | --- | --- |
| Audit logs | `GET /api/v1/audits`, `GET /api/v1/audits/{auditId}` | SUPER_ADMIN |
| Reports | `GET /api/v1/reports/{revenue,payments,refunds,reservations,inventory,occupancy,staff}` | ADMIN, SUPER_ADMIN |
| Hotel admins | `GET/POST /api/v1/users/hotel-admins`, `GET/PATCH /api/v1/users/hotel-admins/{userId}`, `PATCH .../{userId}/active` | SUPER_ADMIN |
| System settings | `GET /api/v1/system-settings`, `PUT /api/v1/system-settings/{settingKey}` | SUPER_ADMIN |

## 7. Audit findings & follow-ups

- README.md still describes MySQL 8 and an early foundation state; the application runs on PostgreSQL 17 with Flyway. Treat README as historical — this document is the current run reference.
- SpringDoc was previously hard-enabled for every profile; it is now env-overridable and disabled under `prod`.
- All other required configuration has safe defaults or is documented in `.env.example`.
