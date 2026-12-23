# Sukiri POS backend

Spring Boot 4 API for the Sukiri Hotel POS. The spec and architecture are in the main project repo, under `docs/`.

## Set up

You need JDK 21 and MySQL 8.

1. Create the databases, their accounts and `.env`. The script asks for the MySQL root password.

   ```powershell
   powershell -ExecutionPolicy Bypass -File scripts\setup-dev-db.ps1
   ```

2. Start the API on http://localhost:8080.

   ```powershell
   .\mvnw spring-boot:run "-Dspring-boot.run.profiles=dev"
   ```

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
