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
- OpenAPI JSON (v1): http://localhost:8080/v3/api-docs/v1
- Health: http://localhost:8080/actuator/health

## Run locally (database in Docker, app via Maven)
```sh
docker compose up -d postgres
mvn spring-boot:run
```

## API versioning
All endpoints live under a version prefix: `/api/v1/devices`. The health endpoint
(`/actuator/health`) is for operations and is not versioned.

**Adding v2**
1. Create `DeviceControllerV2` in the `controller` package, mapped to `/api/v2/devices` (and a `dto/v2`
   package if the shape changes). The service layer is shared.
2. Add an `apiV2()` bean next to `apiV1()` in `OpenApiConfig`, which gives Swagger a second version.
3. Add tests for the new version and keep the `v1` tests running.

Swagger UI has a version selector, and each version has its own document, for example `/v3/api-docs/v1`.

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

### Known gaps

- **Authentication and authorization**: OAuth2 / JWT through Spring Security as a resource server, with
  roles (for example read-only versus manage devices).
- **Rate limiting** and request size limits .
- **Schema management**: Hibernate `ddl-auto=update` is used for convenience; versioned migrations
  (Flyway or Liquibase) are the good option for production.
- **Prod Monitoring**: before going to production, its good to introduce a proper monitoring, and health alerting using Otel or Prometheus.
