# Sukiri POS backend

Spring Boot 4 API for the Sukiri Hotel POS. The spec and architecture are in the main project repo, under `docs/`.

## Set up

You need JDK 21 and MySQL 8.

1. Create the databases, their accounts and `.env`. The script asks for the MySQL root password.

   ```powershell
   powershell -ExecutionPolicy Bypass -File scripts\setup-dev-db.ps1
   ```

   If you already have a `.env` from before logins were added, add `JWT_SECRET`, `BOOTSTRAP_ADMIN_USER` and `BOOTSTRAP_ADMIN_PASSWORD`. See `.env.example`.

2. Start the API on http://localhost:8080.

   ```powershell
   .\mvnw spring-boot:run "-Dspring-boot.run.profiles=dev"
   ```

3. Log in as `admin` with `BOOTSTRAP_ADMIN_PASSWORD` from `.env`. You must then choose your own password.

## Test

```powershell
.\mvnw verify
```

Tests use the separate `sukiri_pos_test` database on real MySQL.

## Profiles

| Profile | Use |
|---|---|
| `dev` | Local development |
| `test` | Automated tests |
| `prod` | The hotel server. Every setting comes from environment variables. |
