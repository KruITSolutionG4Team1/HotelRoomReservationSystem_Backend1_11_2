# Integrate Mailgun with Spring Boot and Render

## Objective

Integrate Mailgun into my existing Spring Boot application for sending transactional emails and ensure it works correctly when deployed on Render, including the free instance.

## 1. Analyze the existing project

Before implementing anything:

- Inspect the existing project structure, dependencies, Java version, and Spring Boot version.
- Review the existing authentication, registration, OTP verification, and forgot password workflows.
- Check the existing email service and configuration.
- Review the Dockerfile and deployment configuration.
- Follow the existing coding conventions and architecture.
- Do not rewrite unrelated functionality or introduce breaking changes.

## 2. Mailgun integration

Use the **Mailgun REST API over HTTPS (port 443)** instead of SMTP because Render's free web services restrict common SMTP ports.

Requirements:

- Use Spring RestClient or an HTTP client compatible with the existing Spring Boot version.
- Use HTTP Basic Authentication.
- Username: `api`
- Password: Mailgun API key.
- Support US and EU Mailgun regions.
- Support plain-text and HTML emails.
- Configure connection and read timeouts.
- Implement proper exception handling and logging.
- Create a reusable email service.

API endpoint:

`POST {MAILGUN_BASE_URL}/v3/{MAILGUN_DOMAIN}/messages`

Use `multipart/form-data` with the following fields:

- `from`
- `to`
- `subject`
- `text` or `html`

## 3. Environment variables

Configure the application to read the following environment variables:

```env
MAILGUN_API_KEY=
MAILGUN_DOMAIN=
MAILGUN_BASE_URL=https://api.mailgun.net
MAILGUN_FROM=
MAILGUN_ENABLED=true
```

Update `application.properties` or `application.yml` according to the existing project configuration.

Requirements:

- Never hardcode credentials.
- Never commit API keys to GitHub.
- Create or update `.env.example` with placeholder values.
- Update `.gitignore` and `.dockerignore`.
- Validate required Mailgun configuration when email sending is enabled.
- Ensure production credentials are injected at runtime, not during Docker image builds.

## 4. Email service

Create or update a reusable email service that supports:

- Sending plain-text emails.
- Sending HTML emails.
- Registration verification emails.
- OTP verification emails.
- Forgot password emails.
- Password reset confirmation emails.
- Welcome emails.

Integrate the service with existing authentication workflows where applicable.

Avoid duplicating existing business logic or creating unnecessary services.

## 5. Email templates

Create professional, responsive HTML email templates for:

- Email verification.
- OTP verification.
- Forgot password.
- Password reset confirmation.
- Welcome email.

Templates should include:

- Application name and logo, if available.
- Clear email title.
- User name, where applicable.
- OTP code or action button.
- Expiration information.
- Security notice.
- Footer.

Follow the existing application branding and safely escape user-provided content.

## 6. Security requirements

- Never expose the Mailgun API key to the frontend.
- Never log OTP codes, passwords, reset tokens, or API keys.
- Do not create an unrestricted public email-sending endpoint.
- Apply rate limiting to OTP and forgot password requests.
- Implement secure OTP generation, expiration, and verification attempt limits.
- Prevent OTP and password reset token reuse.
- Prevent email enumeration attacks.
- Sanitize and validate email addresses.
- Handle Mailgun API failures gracefully.
- Avoid duplicate emails when retrying failed requests.

## 7. Render deployment

Create or update the existing Dockerfile for production deployment.

Requirements:

- Use a multi-stage Docker build.
- Use the Java version compatible with the existing project.
- Support Maven or Gradle according to the project.
- Run the application as a non-root user.
- Keep the Docker image lightweight.
- Bind the application to `0.0.0.0`.
- Read the application port from Render's `PORT` environment variable.
- Do not require a separate startup shell script unless necessary.
- Preserve existing database and migration configurations.

Configure Spring Boot:

```properties
server.port=${PORT:8080}
server.address=0.0.0.0
```

Ensure the application can communicate with Mailgun through HTTPS without requiring SMTP ports.

## 8. Testing

Implement and verify:

- Successful email sending.
- Invalid API key handling.
- Invalid recipient handling.
- Mailgun sandbox recipient restrictions.
- Mailgun API timeout handling.
- Missing environment variables.
- Registration verification workflow.
- OTP verification workflow.
- Forgot password workflow.
- Password reset workflow.
- Docker image build.
- Application startup using production configuration.

Use mocked Mailgun HTTP responses for automated tests. Do not send real emails during automated testing.

## 9. Documentation

Create a `MAILGUN_SETUP.md` file containing:

1. Mailgun account setup.
2. Sandbox domain configuration.
3. Authorized recipient configuration.
4. API key generation.
5. Custom domain configuration.
6. SPF, DKIM, and DMARC configuration.
7. Local development setup.
8. Environment variable configuration.
9. Postman testing instructions.
10. Docker build and run instructions.
11. Step-by-step Render deployment instructions.
12. Troubleshooting common errors.
13. Production security recommendations.

## 10. Acceptance criteria

- Mailgun integration works locally.
- Application builds successfully using Docker.
- Application is compatible with Render free hosting.
- Email sending uses HTTPS instead of SMTP.
- Existing authentication workflows continue working.
- Sensitive credentials are protected.
- Email templates are responsive and reusable.
- Error handling is implemented correctly.
- Automated tests pass.
- Setup and deployment documentation is complete.

## Final instructions

Implement the solution directly in the existing codebase, not just provide example code.

After implementation, provide:

- Implementation summary.
- List of created files.
- List of modified files.
- Required environment variables.
- Local testing commands.
- Docker testing commands.
- Render deployment instructions.
- Test results.
- Remaining manual configuration steps.
- Any limitations or unresolved issues.

Do not modify unrelated modules, remove existing features, or expose sensitive credentials. Do not claim that live email delivery or Render deployment has been verified unless it has actually been tested.