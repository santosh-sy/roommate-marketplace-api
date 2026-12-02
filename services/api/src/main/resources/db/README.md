# Database setup

`local-init.sql` is the complete, idempotent schema (every table, key and index). Use it for a new
database, locally or on Railway:

```bash
psql "$DATABASE_URL_FOR_PSQL" -v ON_ERROR_STOP=1 -f services/api/src/main/resources/db/local-init.sql
```

On Railway, open the Postgres service, copy the `DATABASE_PUBLIC_URL` connection string and pass it
to `psql` as above. Then point the API at the same database with `DATABASE_URL`
(`jdbc:postgresql://HOST:PORT/DB`), `DATABASE_USERNAME` and `DATABASE_PASSWORD`, and keep
`JPA_DDL_AUTO=validate`.

`manual-migrations/` holds the same changes as separate dated files. Use them only to upgrade a
database that already has an older schema; run them in date order (names within a day: as listed
in the README of the feature, or alphabetically if they do not depend on each other):

1. `2026-10-25-*` roommate profiles, groups and enhanced listings
2. `2026-11-27-account-types.sql`
3. `2026-11-27-university-domains-password-reset.sql`
4. `2026-11-27-properties-units-occupancies.sql`
5. `2026-11-27-rent-maintenance.sql`
6. `2026-11-27-listing-disclosure.sql`
7. `2026-11-27-listing-image-files.sql`
8. `2026-12-01-launch-subscribers.sql`
9. `2026-12-02-roommate-messaging.sql`

`dev-seeds/` is optional sample data for local use only. Do not load it in a public deployment.

## First admin

There is no admin signup. Register a normal account, then promote it once:

```sql
UPDATE users SET role = 'ADMIN' WHERE email = 'you@example.com';
```

## Wiping test data

```sql
DO $$ DECLARE t text; BEGIN
  SELECT string_agg(format('%I.%I', schemaname, tablename), ', ') INTO t FROM pg_tables WHERE schemaname = 'public';
  IF t IS NOT NULL THEN EXECUTE 'TRUNCATE TABLE ' || t || ' RESTART IDENTITY CASCADE'; END IF;
END $$;
```
