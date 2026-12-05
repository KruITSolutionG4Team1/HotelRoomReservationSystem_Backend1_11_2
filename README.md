# StayZen Backend

Backend foundation for StayZen, a single-property hotel reservation and operations system.

The backend uses Java 21, Spring Boot 4.0.9, Spring Data JPA, Hibernate, and MySQL 8.

Development status: The foundation is implemented locally. Authentication and the complete API layer are still under development. Do not assume an API endpoint is available until it has been implemented.

## Foundation Status

Implemented in this issue:

- Spring Boot project, Java 21, MySQL connection, JPA/Hibernate, and Flyway.
- Initial database schema with 30 entities and 30 Spring Data repositories.
- Layered package structure using `model/` as the entity package.
- Common API response, pagination, validation, exception handling, and date/time utilities.
- CORS configuration, environment-based configuration, logging, and Actuator health monitoring.
- Setup documentation and tests, including a real MySQL migration test.

Owned outside this issue:

- Thearith owns authentication, JWT, and the final security configuration. The current `permitAll` setup is temporary.
- Feature developers own controller endpoints, business logic, and feature-specific DTOs/mappers.

## 1. Technology Stack

- Java 21
- Spring Boot 4.0.9
- Maven Wrapper
- Spring Web MVC
- Spring Data JPA / Hibernate
- MySQL 8
- Bean Validation
- Spring Boot Actuator
- Spring Security (baseline configuration; authentication and JWT are owned by Thearith)
- Springdoc OpenAPI / Swagger UI

Use the included Maven Wrapper (`./mvnw`) so developers do not need to install Maven separately.

## 2. Prerequisites

All developers need:

- JDK 21
- Git
- MySQL 8 Server, either installed locally or running in Docker
- A terminal that can run the Maven Wrapper

Docker is optional. You do not need Docker if MySQL Server 8 is already installed and running on your computer.

Check Java:

```bash
java -version
```

The output should report Java 21.

## 3. Clone the Repository

```bash
git clone <REPOSITORY_URL>
cd <BACKEND_PROJECT_DIRECTORY>
```

Replace the placeholders with the repository URL and directory name supplied by the team.

## 4. Set Up MySQL

The application expects a MySQL database named `hotel_reservation`.

Choose one of the following methods. You do not need to use both.

### Option A: Use MySQL installed directly on your computer (no Docker)

1. Install MySQL Community Server 8: https://dev.mysql.com/downloads/mysql/
2. Start the MySQL Server service.
3. Open MySQL Workbench or the MySQL command-line client.
4. Create the database:

```sql
CREATE DATABASE hotel_reservation
    CHARACTER SET utf8mb4
    COLLATE utf8mb4_unicode_ci;
```

5. Keep the MySQL hostname, port, username, and password available for your local `.env` configuration.

The default MySQL port is usually `3306`. Use the actual port configured on your computer.

### Option B: Use MySQL 8 with Docker (optional)

If you prefer Docker and do not already have a MySQL server running, you can start a separate development container:

```bash
docker run --name stayzen-mysql \
  -e MYSQL_ROOT_PASSWORD='CHANGE_THIS_LOCAL_PASSWORD' \
  -e MYSQL_DATABASE=hotel_reservation \
  -p 3306:3306 \
  -d mysql:8.0
```

Replace the placeholder with a password you choose locally. Do not commit or share it.

Check that the container is running:

```bash
docker ps --filter name=stayzen-mysql
```

If host port `3306` is already in use, choose another available host port. For example, change the port mapping to `3308:3306`, then use port `3308` in your `.env` JDBC URL.

Do not delete or modify another project's existing database container just to follow this example.

## 5. Configure Environment Variables

Each developer must create their own local `.env` file. Database credentials must never be committed to Git or placed in shared configuration files.

### Step 1: Create `.env`

From the backend project root:

```bash
cp .env.example .env
```

### Step 2: Update your local `.env`

Open `.env` and set the values for your own computer.

Example for a local MySQL Server using port `3306`:

```env
SERVER_PORT=8080
SPRING_DATASOURCE_URL=jdbc:mysql://localhost:3306/hotel_reservation
SPRING_DATASOURCE_USERNAME=root
SPRING_DATASOURCE_PASSWORD=YOUR_LOCAL_MYSQL_PASSWORD
```

Example for a Docker container published on host port `3308`:

```env
SERVER_PORT=8080
SPRING_DATASOURCE_URL=jdbc:mysql://localhost:3308/hotel_reservation
SPRING_DATASOURCE_USERNAME=root
SPRING_DATASOURCE_PASSWORD=YOUR_LOCAL_MYSQL_PASSWORD
```

Use the username and password configured for your own MySQL server. These values are examples; your local credentials may be different.

### Environment variable reference

| Variable | Purpose | Example |
|---|---|---|
| `SERVER_PORT` | Spring Boot HTTP port | `8080` |
| `SPRING_DATASOURCE_URL` | MySQL JDBC connection URL | `jdbc:mysql://localhost:3308/hotel_reservation` |
| `SPRING_DATASOURCE_USERNAME` | MySQL username | `root` |
| `SPRING_DATASOURCE_PASSWORD` | MySQL password | Set privately in your local `.env` |

Use your actual local MySQL port in place of `3308`.

### Important: `.env` is local only

- Do not commit `.env`.
- Do commit `.env.example`, which must contain placeholder values only.
- Each teammate creates and maintains their own `.env`.
- Different developers may use different local MySQL ports and credentials.
- Do not send your real `.env` file or password to teammates.

## 6. Run the Application

### Option A: Use the startup script (macOS/Linux)

The project includes `run-dev.sh` to load `.env` and start Spring Boot.

From the backend project root:

```bash
chmod +x run-dev.sh
./run-dev.sh
```

You only need to run `chmod +x run-dev.sh` once on a machine if the executable permission is not already set.

Stop the application with `Ctrl + C`.

### Option B: Run Maven manually

If you do not use the startup script, load the environment variables in the same terminal session before starting Spring Boot.

For macOS/Linux with zsh or bash:

```bash
set -a
source .env
set +a
```

Then run tests:

```bash
./mvnw clean test
```

Start the application:

```bash
./mvnw spring-boot:run
```

Stop the application with `Ctrl + C`.

### Windows note

`run-dev.sh` is intended for macOS/Linux shells. On Windows, use Git Bash or WSL to run it. Alternatively, set the four environment variables in your PowerShell session and run:

```powershell
.\mvnw.cmd clean test
.\mvnw.cmd spring-boot:run
```

Do not paste a real database password into shared scripts or source files.

## 7. Development Profile and Configuration

Shared configuration:

```text
src/main/resources/application.properties
```

Development profile:

```text
src/main/resources/application-dev.properties
```

The default profile is `dev`. Hibernate is configured with `ddl-auto=validate`. The schema is managed by Flyway migrations, not by automatic Hibernate schema updates.

Do not put private credentials in committed properties files.

### Database migrations

Flyway migrations live in:

```text
src/main/resources/db/migration/
```

Current migrations:

| Version | Purpose |
|---|---|
| `V1__init_schema.sql` | Creates the current application schema |

Behavior:

- The database must be empty before Flyway runs. Create `hotel_reservation` as an empty database first.
- Flyway runs `V1`, then Hibernate validates the resulting schema.
- Do not run migration SQL manually through phpMyAdmin or MySQL Workbench; start the application so Flyway can track it.
- Never edit a migration that has already been applied. Add a new versioned migration instead.
- Do not switch `ddl-auto` back to `update` or `create` for shared environments.
- Most tests use an isolated H2 database. `DatabaseMigrationTest` runs the real MySQL `V1` migration in a Testcontainers MySQL instance when Docker is available and is skipped otherwise.

### Transaction conventions

- Service methods that create, update, or delete data must use `@Transactional`.
- Read-only service methods should use `@Transactional(readOnly = true)`.
- Controllers must not manage transactions.
- Repository methods inherit Spring Data transaction behavior; service methods define business transaction boundaries.

## 8. Verify the Application

When Spring Boot starts successfully, the terminal should show a message similar to:

```text
Started HotelReservationSystemApplication
```

The application should be available at:

```text
http://localhost:8080
```

### Health endpoint

When the health endpoint is available, check it with:

```bash
curl -i http://localhost:8080/actuator/health
```

A healthy response should return HTTP 200 and a status similar to:

```json
{
  "status": "UP"
}
```

If the endpoint returns `401 Unauthorized` or `403 Forbidden`, review the current Spring Security configuration with the backend team. Do not disable security as a workaround.

## 9. API Documentation

The project configuration enables Springdoc API documentation and Swagger UI. Once the application and documentation dependencies are running, the usual local paths are:

- Swagger UI: http://localhost:8080/swagger-ui/index.html
- OpenAPI JSON: http://localhost:8080/v3/api-docs

These pages may show few or no operations until controllers and endpoints have been implemented.

### Common API response format

All REST endpoints use the `/api/v1` prefix. Controllers currently provide the route groups only; feature endpoints are owned by their feature developers.

Successful response:

```json
{
  "success": true,
  "message": "Success",
  "data": {},
  "timestamp": "2026-12-05T00:00:00Z"
}
```

Error response handled by the global exception handler:

```json
{
  "success": false,
  "message": "Missing resource",
  "timestamp": "2026-12-05T00:00:00Z",
  "path": "/api/v1/example"
}
```

Validation error response:

```json
{
  "success": false,
  "message": "Validation failed",
  "errors": {
    "email": "must not be blank"
  },
  "timestamp": "2026-12-05T00:00:00Z",
  "path": "/api/v1/users"
}
```

Rules:

- `data` and `errors` are omitted when they are `null`.
- `timestamp` is an ISO-8601 UTC instant.
- `path` is included for errors produced by the global exception handler.
- Paginated results use `PageResponse<T>`: `items`, `page`, `size`, `totalItems`, `totalPages`, `hasNext`, `hasPrevious`.
- Pagination requests use `page`, `size`, `sortBy`, and `sortDir`; defaults are page `0`, size `20`, sort by `id`, descending.
- Status codes follow the HTTP conventions: `200` success, `201` created, `400` validation or bad request, `401` unauthenticated, `403` forbidden, `404` not found, `409` conflict, `500` internal error.

## 10. Project Package Structure

The current project uses a layered package structure under:

```text
src/main/java/com/hotel/hotel_reservation_system/
├── config/
├── controller/
├── dto/
├── enums/
├── exception/
├── mapper/
├── model/
├── repository/
├── security/
├── service/
│   └── impl/
├── util/
└── HotelReservationSystemApplication.java
```

The team has confirmed `model/` as the final entity package name. Keep this name and do not create a duplicate `entity/` package. `util/` is part of the current structure. Avoid duplicate packages and do not implement another developer's assigned entities or security configuration.

## 11. Git and Secret Protection

The repository should include:

- `application.properties`
- `application-dev.properties`
- `.env.example`
- `.gitignore`
- `run-dev.sh`

Your private `.env` file must remain local and must not be committed.

Check that Git ignores `.env`:

```bash
git check-ignore .env
```

Check that `.env` is not tracked:

```bash
git ls-files | grep -E '(^|/)\.env$'
```

The second command should return no output.

Before committing configuration changes, review what will be committed:

```bash
git status
git diff
git diff --cached
```

If a real credential was committed previously, changing `.gitignore` is not enough. Rotate the credential and coordinate repository-history cleanup with the repository maintainers.

## 12. Common Troubleshooting

### Database connection refused

- Confirm that your MySQL Server or Docker container is running.
- Confirm that the host port in `SPRING_DATASOURCE_URL` matches your actual MySQL port.
- Confirm that the `hotel_reservation` database exists.
- Check your username and password locally without sharing them.

### Could not resolve placeholder

Spring Boot cannot find one or more required environment variables.

- Confirm that `.env` exists in the backend project root.
- If using `run-dev.sh`, run it from the project; the script should load `.env` before starting the application.
- If running Maven manually, load `.env` in the same terminal session:

```bash
set -a
source .env
set +a
```

Then restart the application.

### Port 8080 is already in use

Another process is using the configured server port.

- Stop the other process, or
- Change `SERVER_PORT` in your local `.env` to another available port, such as `8081`.

### Maven Wrapper permission denied (macOS/Linux)

```bash
chmod +x mvnw
./mvnw clean test
```

### Health endpoint returns 401 or 403

Review the current Spring Security filter-chain configuration with the developer responsible for security. Do not create a second `SecurityFilterChain` or disable authentication without team agreement.

## 13. Team Development Rules

- Use Java 21.
- Use the Maven Wrapper (`./mvnw` or `mvnw.cmd`) for builds and tests.
- Docker is optional; developers may use a locally installed MySQL 8 Server.
- Use the shared database name `hotel_reservation` and follow the team's agreed schema.
- Keep local credentials in `.env`; never commit `.env`.
- Commit `.env.example` with placeholder values only.
- Commit the shared `run-dev.sh` startup script.
- Coordinate entity ownership, relationships, and database naming before implementing shared entities.
- Coordinate authentication, authorization, and `SecurityConfig` changes with the security owner.
- Use the agreed `/api/v1` API prefix and shared response conventions when implementing endpoints.
- Run tests before pushing changes.
- Do not overwrite another developer's work or create duplicate configuration beans.

### Security ownership

- Thearith owns authentication, JWT, and the final security configuration.
- The current `permitAll` setup in `SecurityConfig` is accepted only as a temporary setting until authentication is integrated.
- This foundation issue owns CORS and the baseline security wiring; coordinate with Thearith before changing `SecurityConfig`.

Project: StayZen — Single-Property Hotel Reservation and Operations System
Backend: Spring Boot / Java 21 / MySQL 8
