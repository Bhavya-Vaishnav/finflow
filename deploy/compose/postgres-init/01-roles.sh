#!/bin/bash
# Runs once, on an empty data volume. One database and two roles per business service:
# <name>_migrator owns the schema (Flyway), <name>_app is the runtime role.
# No "set -u" here: the postgres entrypoint may source this file.

create_service_db() {
    psql -v ON_ERROR_STOP=1 --username "$POSTGRES_USER" --dbname postgres \
        -v db="$1" -v migrator="$1_migrator" -v migrator_pw="$2" -v app="$1_app" -v app_pw="$3" <<'SQL'
CREATE ROLE :"migrator" LOGIN PASSWORD :'migrator_pw';
CREATE ROLE :"app" LOGIN PASSWORD :'app_pw';
CREATE DATABASE :"db" OWNER :"migrator";
REVOKE ALL ON DATABASE :"db" FROM PUBLIC;
GRANT CONNECT ON DATABASE :"db" TO :"app";
SQL
}

create_service_db identity "${IDENTITY_MIGRATOR_PASSWORD:?}" "${IDENTITY_APP_PASSWORD:?}"
create_service_db finance "${FINANCE_MIGRATOR_PASSWORD:?}" "${FINANCE_APP_PASSWORD:?}"
