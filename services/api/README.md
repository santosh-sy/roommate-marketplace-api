## Local Database Setup

The `dev` Spring profile (`src/main/resources/application-dev.yml`) expects a
local PostgreSQL database named `roommate_marketplace` on `localhost:5432`,
and must be selected explicitly. Hibernate defaults to `ddl-auto=validate`;
schema changes must be applied through a reviewed SQL migration or the fresh
database bootstrap, never inferred from JPA entities. If PostgreSQL is ever
reinstalled and the local data is wiped, rebuild it with the two scripts below.

**Prerequisites:** the `DATABASE_PASSWORD` and `JWT_SECRET` environment
variables must be set the same way you normally run this app locally
(shell profile, IntelliJ run config, etc.) — this rebuild doesn't change
that.

1. Create the database (run against the default `postgres` maintenance DB):

   ```bash
   psql postgres -f scripts/create-local-database.sql
   ```

2. Create all tables, keys, and indexes from the current entity model:

   ```bash
   psql -d roommate_marketplace -f src/main/resources/db/local-init.sql
   ```

3. Start the app as usual:

   ```bash
   export SPRING_PROFILES_ACTIVE=dev
   export DATABASE_URL=jdbc:postgresql://localhost:5432/roommate_marketplace
   export JPA_DDL_AUTO=validate
   export JPA_SHOW_SQL=false
   ./gradlew bootRun
   ```

   Hibernate will require the schema to match the entities and will not alter
   it.

Both scripts are safe to re-run — they only create what's missing.

If you ever add or change an `@Entity`, update
`src/main/resources/db/local-init.sql` to match, so a future rebuild stays
in sync with the code (this project has no Flyway/Liquibase migrations —
the bootstrap and reviewed manual migrations remain consistent).
