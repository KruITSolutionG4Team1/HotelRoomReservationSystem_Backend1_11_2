# Mailgun Setup Guide

Mailgun transactional email integration for the Hotel Reservation System (Spring Boot), sent over the **Mailgun REST API on HTTPS (port 443)** — no SMTP ports are used, so the app works on Render's free instance.

## Table of contents

1. [Mailgun account setup](#1-mailgun-account-setup)
2. [Sandbox domain configuration](#2-sandbox-domain-configuration)
3. [Authorized recipient configuration](#3-authorized-recipient-configuration)
4. [API key generation](#4-api-key-generation)
5. [Custom domain configuration](#5-custom-domain-configuration)
6. [SPF, DKIM, and DMARC configuration](#6-spf-dkim-and-dmarc-configuration)
7. [Local development setup](#7-local-development-setup)
8. [Environment variable configuration](#8-environment-variable-configuration)
9. [Postman testing instructions](#9-postman-testing-instructions)
10. [Docker build and run instructions](#10-docker-build-and-run-instructions)
11. [Step-by-step Render deployment instructions](#11-step-by-step-render-deployment-instructions)
12. [Troubleshooting common errors](#12-troubleshooting-common-errors)
13. [Production security recommendations](#13-production-security-recommendations)

---

## 1. Mailgun account setup

1. Create an account at <https://mailgun.com> (a free trial / Foundation plan is enough to start).
2. Verify your account email address from the Mailgun dashboard.
3. Open **Domains** in the left-hand menu. Mailgun assigns you a sandbox domain such as `sandbox-xxxxxx.mailgun.org` automatically.

## 2. Sandbox domain configuration

1. In **Domains**, select your sandbox domain (e.g. `sandbox-1234567890abcdef1234567890abcdef.mailgun.org`).
2. Copy the sandbox domain — it becomes `MAILGUN_DOMAIN`.
3. Sandbox domains can only send to **authorized recipients** (see section 3). This is ideal for development and QA.
4. The API base URL stays `https://api.mailgun.net` for sandbox domains (both US and EU regions use the same endpoint for sandbox; region matters for real domains — see section 8).

## 3. Authorized recipient configuration

While your domain is a sandbox domain:

1. Go to **Domains → (your sandbox domain) → Authorized Recipients**.
2. Click **Add Authorized Recipient** and add every email address that should receive test emails (e.g. `you@example.com`).
3. Mailgun sends a confirmation email to each address — click the confirmation link.
4. Only confirmed recipients will receive mail from a sandbox domain; everyone else gets a Mailgun rejection.

To send to arbitrary recipients, verify a custom domain (sections 5–6) or upgrade to a paid plan that allows any recipient.

## 4. API key generation

1. In the dashboard open **API Keys**.
2. Click **Create API Key** (or **Add API Key**).
3. Name it (e.g. `hotel-reservation-prod`) and copy the key immediately — **Mailgun shows it only once**.
4. Store it as the `MAILGUN_API_KEY` environment variable (never commit it to Git; `.env` is git-ignored and docker-ignored).
5. The app sends with HTTP Basic Auth where the username is always `api` and the password is this key.

## 5. Custom domain configuration

For production email from your own brand (e.g. `mail.yourdomain.com` or `no-reply@yourdomain.com`):

1. **Domains → Add New Domain** and enter your sending domain.
2. Mailgun shows the required DNS records (CNAME/MX for tracking, plus SPF/DKIM TXT records).
3. Add those records at your DNS provider (Cloudflare, Route53, GoDaddy, …).
4. Wait for the domain status to become **Verified** in Mailgun (can take up to 24–48 h for DNS propagation).
5. Set `MAILGUN_DOMAIN` to the verified domain and `MAILGUN_FROM` to e.g. `StayZen <no-reply@yourdomain.com>`.

## 6. SPF, DKIM, and DMARC configuration

Mailgun's domain page shows the exact records to create. Typical setup:

| Record type | Host | Value | Purpose |
|---|---|---|---|
| TXT (SPF) | `@` or `mail` | `v=spf1 include:mailgun.org ~all` | Authorizes Mailgun to send for your domain |
| TXT (DKIM) | `k1._domainkey` | Mailgun-provided public key | Cryptographically signs messages |
| TXT (DMARC) | `_dmarc` | `v=DMARC1; p=none;` (start strict with `p=quarantine` later) | Tells receivers how to handle failures |
| CNAME | `email` / `o1` | Mailgun tracking hosts | Opens/clicks tracking (optional) |

After adding records, click **Verify DNS Records** in Mailgun. SPF and DKIM must show as verified before deliverability is reliable.

## 7. Local development setup

```bash
# 1. Clone and enter the project
cd hotel_reservation_system

# 2. Configure environment
cp .env.example .env
# edit .env: set MAILGUN_* values (see section 8)
# For local testing without real email leave MAILGUN_ENABLED=false —
# the app starts normally and email sending is skipped with a log line.

# 3. Run with the dev profile
set -a; source .env; set +a
./mvnw spring-boot:run
```

Local checklist:

- Postgres running (local or Docker) as configured in `.env`.
- `MAILGUN_ENABLED=true` + valid key/domain/from to actually send.
- Use the **sandbox domain** and your own address as an **authorized recipient** (section 3).
- Run automated tests (no real emails are ever sent — HTTP is mocked):
  ```bash
  ./mvnw test
  ```

## 8. Environment variable configuration

| Variable | Required | Default | Description |
|---|---|---|---|
| `MAILGUN_ENABLED` | yes | `false` (`true` in prod profile) | Master switch; validation of the other vars runs only when `true` |
| `MAILGUN_API_KEY` | when enabled | — | API key from section 4 (Basic-auth password) |
| `MAILGUN_DOMAIN` | when enabled | — | Sending domain (sandbox or verified custom domain) |
| `MAILGUN_BASE_URL` | no | `https://api.mailgun.net` | Use `https://api.eu.mailgun.net` for EU-region domains |
| `MAILGUN_FROM` | when enabled | — | From header, e.g. `StayZen <no-reply@example.com>` |
| `MAILGUN_CONNECT_TIMEOUT_MS` | no | `5000` | HTTP connect timeout (ms) |
| `MAILGUN_READ_TIMEOUT_MS` | no | `10000` | HTTP read timeout (ms) |
| `APP_FRONTEND_BASE_URL` | yes | `http://localhost:3000` | Base URL used in verification/reset/welcome links |

If `MAILGUN_ENABLED=true` and any required value is missing, the application **fails fast at startup** with a message naming the missing variables — it never starts half-configured.

Example `.env`:

```env
MAILGUN_ENABLED=true
MAILGUN_API_KEY=key-xxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxx
MAILGUN_DOMAIN=sandbox-1234567890abcdef1234567890abcdef.mailgun.org
MAILGUN_BASE_URL=https://api.mailgun.net
MAILGUN_FROM=StayZen <no-reply@sandbox-1234567890abcdef1234567890abcdef.mailgun.org>
MAILGUN_CONNECT_TIMEOUT_MS=5000
MAILGUN_READ_TIMEOUT_MS=10000
APP_FRONTEND_BASE_URL=https://your-app.onrender.com
```

## 9. Postman testing instructions

The app itself exposes the auth endpoints that trigger emails; the Mailgun API can also be called directly:

**A. Send through the app (recommended)**

1. `POST {{base_url}}/api/v1/auth/register` with a JSON body:
   ```json
   { "fullName": "Test User", "email": "you@example.com", "phone": "+85512345678", "password": "Password1!" }
   ```
2. `POST {{base_url}}/api/v1/auth/request-otp` with `{ "email": "you@example.com" }` → generic `200` message.
3. Read the 6-digit code from the received email and `POST {{base_url}}/api/v1/auth/verify-otp`:
   ```json
   { "email": "you@example.com", "code": "123456" }
   ```

**B. Call Mailgun directly (sanity check of key/domain)**

1. Method: `POST`, URL: `https://api.mailgun.net/v3/YOUR_DOMAIN/messages`
2. **Authorization**: Basic Auth — username `api`, password `YOUR_API_KEY`
3. **Body**: `form-data` with fields `from`, `to`, `subject`, `text` (or `html`)
4. Expected: `200` with `{ "id": "...", "message": "Queued. Thank you." }`

## 10. Docker build and run instructions

```bash
# Build the image (multi-stage, non-root runtime, no secrets baked in)
docker build -t hotel-reservation-system .

# Run — pass Mailgun config at runtime, never at build time
docker run --rm -p 8080:8080 \
  -e SPRING_DATASOURCE_URL=jdbc:postgresql://host.docker.internal:5432/hotel_reservation \
  -e SPRING_DATASOURCE_USERNAME=stayzen_user \
  -e SPRING_DATASOURCE_PASSWORD=... \
  -e APP_JWT_SECRET=... \
  -e APP_FRONTEND_BASE_URL=http://localhost:3000 \
  -e MAILGUN_ENABLED=true \
  -e MAILGUN_API_KEY=key-xxxx \
  -e MAILGUN_DOMAIN=your.domain \
  -e MAILGUN_FROM='StayZen <no-reply@your.domain>' \
  hotel-reservation-system
```

Notes:

- The container reads `PORT` from the environment (Render assigns it) and binds to `0.0.0.0`.
- `.env` files are excluded via `.dockerignore`; secrets must be injected with `-e` / `--env-file` or your platform's secret store.
- The image contains only the JRE and the application jar (multi-stage Maven build).

## 11. Step-by-step Render deployment instructions

1. Push the repository to GitHub (without `.env` — it is git-ignored).
2. On <https://dashboard.render.com> click **New → Web Service** and connect the repo.
3. Configure the service:
   - **Runtime**: Docker
   - **Dockerfile path**: `Dockerfile`
   - **Instance type**: Free (works — all email goes over HTTPS/443)
4. Add a **Postgres** instance (Render → New → Postgres) and copy its connection string.
5. Under **Environment**, add:

   | Key | Value |
   |---|---|
   | `SPRING_PROFILES_ACTIVE` | `prod` |
   | `SPRING_DATASOURCE_URL` | from Render Postgres (use the internal URL) |
   | `SPRING_DATASOURCE_USERNAME` | from Render Postgres |
   | `SPRING_DATASOURCE_PASSWORD` | from Render Postgres |
   | `APP_JWT_SECRET` | `openssl rand -base64 64` output |
   | `APP_FRONTEND_BASE_URL` | your Render app URL, e.g. `https://hotel-reservation-system.onrender.com` |
   | `MAILGUN_ENABLED` | `true` |
   | `MAILGUN_API_KEY` | from section 4 |
   | `MAILGUN_DOMAIN` | from section 2 or 5 |
   | `MAILGUN_FROM` | `StayZen <no-reply@your.domain>` |
   | `MAILGUN_BASE_URL` | `https://api.mailgun.net` (EU: `https://api.eu.mailgun.net`) |

6. Deploy. Render injects `PORT`; the app binds `0.0.0.0:$PORT`.
7. Check **Logs** — the app starts only if all required Mailgun variables are present (fail-fast validation).
8. Smoke-test: register a user against the production URL and confirm the verification/OTP email arrives.
9. If you use a custom domain, finish sections 5–6 **before** going live so SPF/DKIM pass.

## 12. Troubleshooting common errors

| Symptom | Cause | Fix |
|---|---|---|
| Startup fails: `Mailgun email sending is enabled but the following configuration is missing: ...` | `MAILGUN_ENABLED=true` with blank key/domain/from | Set the missing environment variables and restart |
| `Mailgun authentication failed. Check MAILGUN_API_KEY` (HTTP 401/403) | Wrong or revoked API key | Regenerate the key (section 4) and update the env var |
| `Mailgun rejected the email request...` (HTTP 400) | Invalid recipient, malformed from, or wrong domain | Check `MAILGUN_FROM`, `MAILGUN_DOMAIN`, and recipient address; on sandbox domains confirm the recipient is authorized (section 3) |
| Recipient says they never got the mail (sandbox) | Recipient not authorized / not confirmed | Add + confirm them under Authorized Recipients |
| `Mailgun API request timed out or could not connect` | Network egress issue or too-short timeout | Verify outbound HTTPS (443) is allowed; raise `MAILGUN_READ_TIMEOUT_MS` |
| `Unable to send verification email. Please try again.` (HTTP 503) | Any send failure during an auth flow — transaction rolled back, nothing half-sent | Fix the underlying Mailgun error; the client can safely retry (no duplicate tokens/OTPs) |
| Emails in spam / no SPF-DKIM pass | DNS records missing or unverified | Section 6 — re-verify DNS in Mailgun |
| EU domain slow/failing | Using the US endpoint for an EU domain | Set `MAILGUN_BASE_URL=https://api.eu.mailgun.net` |
| Rate limit HTTP 429 on auth endpoints | `AuthRateLimiter` (default 10/min per action+IP+email) | Wait a minute or tune `APP_AUTH_RATE_LIMIT_*` |

## 13. Production security recommendations

- **Never** commit `MAILGUN_API_KEY` — `.env` is git-ignored and docker-ignored; use Render's environment variables (or a secret manager) only.
- Never expose Mailgun credentials to the frontend; the API key stays server-side.
- Keep `MAILGUN_ENABLED=true` + full config in production; fail-fast validation prevents silent mail outages.
- Rotate the API key periodically and immediately if it leaks (Mailgun → API Keys → Delete).
- Use a dedicated sending domain with SPF/DKIM/DMARC verified; start DMARC with `p=none`, monitor, then move to `p=quarantine`.
- Prefer a subdomain for transactional mail (e.g. `mail.example.com`) so marketing reputation cannot damage it.
- Keep OTP/verification security settings at their defaults unless you have a reason to change them:
  - OTP: 6 digits, `SecureRandom`, SHA-256-hashed at rest, 10-minute expiry, 5 attempts, single-use (`app.auth.otp.*`).
  - Reset tokens: SHA-256-hashed, 15-minute expiry, single-use; all refresh tokens revoked on reset.
- Rate limiting is applied to every public auth endpoint (`app.auth.rate-limit.*`); do not disable it.
- The app never logs OTP codes, passwords, reset tokens, or the API key — keep it that way when adding logging.
- Use HTTPS for `APP_FRONTEND_BASE_URL` so emailed links are not downgraded.
