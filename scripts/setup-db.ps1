<#
Creates the development and test databases, their two accounts, and .env.
Asks for the MySQL root password, which is not stored.
Existing databases are kept. An existing .env is never replaced.
#>
param(
    [string]$MysqlExe = 'C:\Program Files\MySQL\MySQL Server 8.0\bin\mysql.exe',
    [int]$Port = 3306
)
$ErrorActionPreference = 'Stop'

$envFile = Join-Path (Split-Path $PSScriptRoot -Parent) '.env'
if (Test-Path $envFile) { throw '.env already exists. Move it away first if you want new passwords.' }
if (-not (Test-Path $MysqlExe)) { throw "mysql.exe was not found at $MysqlExe. Pass its location with -MysqlExe." }

function New-Password {
    $bytes = New-Object byte[] 18
    $random = [Security.Cryptography.RandomNumberGenerator]::Create()
    $random.GetBytes($bytes)
    # The suffix satisfies MySQL's password rules.
    ([BitConverter]::ToString($bytes) -replace '-', '') + 'Aa_1'
}

function New-JwtSecret {
    $bytes = New-Object byte[] 48
    $random = [Security.Cryptography.RandomNumberGenerator]::Create()
    $random.GetBytes($bytes)
    [Convert]::ToBase64String($bytes)
}

$appPassword = New-Password
$flywayPassword = New-Password

$sql = @"
CREATE DATABASE IF NOT EXISTS sukiri_pos CHARACTER SET utf8mb4;
CREATE DATABASE IF NOT EXISTS sukiri_pos_test CHARACTER SET utf8mb4;
CREATE USER IF NOT EXISTS 'sukiri_app'@'localhost' IDENTIFIED BY '$appPassword';
CREATE USER IF NOT EXISTS 'sukiri_flyway'@'localhost' IDENTIFIED BY '$flywayPassword';
ALTER USER 'sukiri_app'@'localhost' IDENTIFIED BY '$appPassword';
ALTER USER 'sukiri_flyway'@'localhost' IDENTIFIED BY '$flywayPassword';
GRANT SELECT, INSERT ON sukiri_pos.* TO 'sukiri_app'@'localhost';
GRANT SELECT, INSERT ON sukiri_pos_test.* TO 'sukiri_app'@'localhost';
GRANT ALL PRIVILEGES ON sukiri_pos.* TO 'sukiri_flyway'@'localhost' WITH GRANT OPTION;
GRANT ALL PRIVILEGES ON sukiri_pos_test.* TO 'sukiri_flyway'@'localhost' WITH GRANT OPTION;
"@

$askForPassword = $null -eq $env:MYSQL_PWD
if ($askForPassword) {
    $secure = Read-Host 'MySQL root password' -AsSecureString
    $env:MYSQL_PWD = (New-Object Net.NetworkCredential('', $secure)).Password
}
try {
    $sql | & $MysqlExe --protocol=TCP --host=localhost --port=$Port --user=root
    if ($LASTEXITCODE -ne 0) { throw 'MySQL reported an error. .env was not created.' }
}
finally {
    if ($askForPassword) { Remove-Item Env:MYSQL_PWD -ErrorAction SilentlyContinue }
}

$lines = @(
    'DB_USER=sukiri_app'
    "DB_PASSWORD=$appPassword"
    'FLYWAY_USER=sukiri_flyway'
    "FLYWAY_PASSWORD=$flywayPassword"
    "JWT_SECRET=$(New-JwtSecret)"
    'BOOTSTRAP_ADMIN_USER=admin'
    "BOOTSTRAP_ADMIN_PASSWORD=$(New-Password)"
)
if ($Port -ne 3306) {
    $options = 'connectionTimeZone=UTC&forceConnectionTimeZoneToSession=true'
    $lines += "DB_URL=jdbc:mysql://localhost:${Port}/sukiri_pos?$options"
    $lines += "TEST_DB_URL=jdbc:mysql://localhost:${Port}/sukiri_pos_test?$options"
}
[IO.File]::WriteAllLines($envFile, [string[]]$lines)
Write-Host 'Databases are ready and .env was created.'
Write-Host 'The first login is admin, with BOOTSTRAP_ADMIN_PASSWORD from .env.'
