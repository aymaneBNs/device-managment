# Device API

REST API for managing devices. Java 21, Spring Boot 3.5, PostgreSQL, Springdoc OpenAPI.

> [!IMPORTANT]
> **Security:** the requirements do not define authentication or authorization, so the API is
> deliberately **open (no login, no tokens)**. Basic hardening is in place; see
> [Security](#-security) for what is covered and what a production setup would add.

## Prerequisites
- JDK 21, Maven 3.9+
- Docker (for Compose and for the PostgreSQL the tests connect to)

## Run everything with Docker Compose
```sh
docker compose up --build
```
- API: http://localhost:8080
- Swagger UI: http://localhost:8080/swagger-ui.html
- OpenAPI JSON: http://localhost:8080/v3/api-docs
- Health: http://localhost:8080/actuator/health

## Run locally (database in Docker, app via Maven)
```sh
docker compose up -d postgres
mvn spring-boot:run
```

## Tests
The integration tests use the real PostgreSQL from Compose, so start it first:
```sh
docker compose up -d postgres
mvn test
```
## Configuration
| Variable | Default |
|----------|---------|
| `DB_URL` | `jdbc:postgresql://localhost:5432/devices` |
| `DB_USER` | `devices` |
| `DB_PASSWORD` | `devices` |
| `SERVER_PORT` | `8080` |
| `PAGE_DEFAULT_SIZE` | `10` |
| `PAGE_MAX_SIZE` | `100` |

## 🔒 Security

> [!IMPORTANT]
> **No authentication or authorization is implemented.** Anyone who can reach the API can read,
> change and delete devices. This is a conscious decision: the requirements do not mention it, and
> inventing a user and role model would add code the task does not ask for. **We do not expose this
> service publicly as is.**

### Known gaps and what production would add

- **Authentication and authorization**: OAuth2 / JWT through Spring Security as a resource server, with
  roles (for example read-only versus manage devices).
- **Rate limiting** and request size limits .
- **Swagger UI and `/v3/api-docs`** are enabled everywhere; disable them in production
  (`springdoc.swagger-ui.enabled=false`, `springdoc.api-docs.enabled=false`).
- **Schema management**: Hibernate `ddl-auto=update` is used for convenience; versioned migrations
  (Flyway or Liquibase) are the good option for production.
