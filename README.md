# FinFlow

Multi-tenant financial management and double-entry accounting backend for small businesses.
Requirements: [SRS v1.1](docs/srs) with [approved amendments](docs/srs/v1.2-amendments.md).
Decisions: [docs/adr](docs/adr).

**Status:** M1 in progress: Identity and Organization database schema. No business APIs yet.

## Layout

| Path | Contents |
| --- | --- |
| `finflow-common` | Technical building blocks only |
| `services/identity-org-service` | Identity and Organization (port 8081) |
| `services/finance-core-service` | Finance Core skeleton until M2 (port 8082) |
| `gateway` | API gateway, no routes until M1.5 (port 8080) |
| `deploy/compose` | Local environment |

Inside a service, code is packaged by module, then role: `<module>/{controller,service,entity,repository,dto}`
(with optional `adapter`/`config` packages for technical adapters).
ArchUnit enforces the dependency direction. Persistence uses Spring Data JPA / Hibernate
(`ddl-auto: validate`) over Flyway migrations, with `@Query` / `@NativeQuery` for custom queries.

## Prerequisites

JDK 21 and Docker with Compose v2. Maven comes from the wrapper.

## Build and test

    ./mvnw verify

Integration tests start PostgreSQL 18 through Testcontainers, so Docker must be running.

## Run

    cp deploy/compose/.env.example deploy/compose/.env    # then edit the passwords
    docker compose -f deploy/compose/compose.yaml up --build --wait
    curl http://localhost:8081/actuator/health/readiness

The role script runs only on an empty data volume. After changing a password, run
`docker compose -f deploy/compose/compose.yaml down -v` (this deletes local data).

## Database roles

Each business service has its own database, a migration role (`*_migrator`, used by Flyway) and a
runtime role (`*_app`) that cannot change the schema or reach the other database.

## Contributing

Short-lived `feat/`, `fix/` and `chore/` branches, Conventional Commits, pull request into `main`,
rebase-merge. Protect `main` and require the `verify`, `secret-scan` and `smoke` checks.
