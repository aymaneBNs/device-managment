# Device API

REST API for managing devices. Java 21, Spring Boot 3.5, PostgreSQL, Springdoc OpenAPI.

> [!IMPORTANT]
> **Security:** the requirements do not define authentication or authorization, so the API is
> deliberately **open (no login, no tokens)**. Basic hardening is in place; see
> [Security](#-security) for what is covered and what a production setup would add.

## Prerequisites
- JDK 21, Maven 3.9+
- Docker (for Compose, and for the PostgreSQL that the tests start themselves through Testcontainers)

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

## Concurrency
`Device` has a JPA `@Version` column (optimistic locking). If two requests change the same device at the
same moment, one commits and the other fails with `409 Conflict` ("modified concurrently, retry"), so an
update is never silently lost. A delete racing with a state change is also safe: a device cannot be deleted
while another request is marking it `IN_USE`.

The version is not part of the API: it protects requests that overlap on the server, not a client that
read a device a while ago and writes back later.

## Updating a device
| Method | Body | Meaning |
|--------|------|---------|
| `PUT /api/v1/devices/{id}` | `name`, `brand` and `state`, **all required** | Full update: the device becomes exactly what you send. Repeating it gives the same result. A missing field is a `400`. |
| `PATCH /api/v1/devices/{id}` | any of `name`, `brand`, `state` | Partial update: fields you leave out are unchanged. |

Both follow the same rules: `creationTime` and `id` never change, and a device in use keeps its name and
brand (`409`) but can still be released by changing its state.

## Errors
All errors are RFC 9457 problem details (`application/problem+json`). Invalid input returns `400` with an
`errors` list naming each field, for example `{"field": "name", "message": "must not be blank"}`.
Unknown JSON fields are rejected, so a typo in a `PATCH` is an error, not a silent no-op. Unexpected
failures return a generic `500`; details are only logged.

## Database schema
Flyway owns the schema (`src/main/resources/db/migration`) and Hibernate only validates it
(`ddl-auto=validate`). The migrations also add `CHECK` constraints (non-blank name and brand, valid state),
so the rules hold even for writers that do not go through this code. The entity enforces the business rules
itself (`Device.create`, `Device.update`), so the service cannot forget them.

A database created by the previous `ddl-auto=update` setup is baselined at version 1 automatically.
Never edit an applied migration, add a new `V<n>__*.sql`.

## Tests
```sh
mvn test
```
Only Docker is needed: the integration tests start a throwaway PostgreSQL with Testcontainers, apply the
Flyway migrations to it, and include real multi-threaded race tests.

> Use JDK 21. Newer JDKs (23+) disable annotation processing by default, so Lombok does nothing and the
> build fails with "cannot find symbol".
>
> With Colima, point Testcontainers at its socket:
> `export DOCKER_HOST=unix://$HOME/.colima/default/docker.sock TESTCONTAINERS_DOCKER_SOCKET_OVERRIDE=/var/run/docker.sock`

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
- **Stale client writes**: a client that read a device earlier can overwrite newer changes. Exposing the version
  (ETag / `If-Match`) would close that.
- **Prod Monitoring**: before going to production, its good to introduce a proper monitoring, and health alerting using Otel or Prometheus.
