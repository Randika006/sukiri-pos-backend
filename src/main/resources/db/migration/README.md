# Database migrations

- Name files `V<number>__<description>.sql`, for example `V1__create_users.sql`.
- Never edit a migration after it is merged. Add a new one instead.
- The application account can only `SELECT` and `INSERT` by default. For each table that it may also change, grant that in the migration:

  ```sql
  GRANT UPDATE, DELETE ON users TO '${app_user}'@'${app_host}';
  ```

- Do not grant it on `stock_movement`, `approval` or `audit_log`. Those tables are add-only.
