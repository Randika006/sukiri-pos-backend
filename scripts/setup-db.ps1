<#
Creates the databases, their two accounts, and .env. Run it once on each computer, also on a server.
sukiri_pos holds real work, sukiri_pos_demo sample data, sukiri_pos_test automated tests, and sukiri_pos_restore is
where a backup can be tried out.
Asks for the MySQL root password, which is not stored.
Existing databases are kept. An existing .env is never replaced.
#>
param(
    [string]$MysqlBin,
    [int]$Port = 3306
)
$ErrorActionPreference = 'Stop'

. (Join-Path $PSScriptRoot 'common.ps1')
if (Test-Path $envFile) { throw '.env already exists. Move it away first if you want new passwords.' }
$mysql = Find-MysqlTool 'mysql' $MysqlBin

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
CREATE USER IF NOT EXISTS 'sukiri_app'@'localhost' IDENTIFIED BY '$appPassword';
CREATE USER IF NOT EXISTS 'sukiri_flyway'@'localhost' IDENTIFIED BY '$flywayPassword';
ALTER USER 'sukiri_app'@'localhost' IDENTIFIED BY '$appPassword';
ALTER USER 'sukiri_flyway'@'localhost' IDENTIFIED BY '$flywayPassword';

"@
foreach ($database in 'sukiri_pos', 'sukiri_pos_demo', 'sukiri_pos_test', 'sukiri_pos_restore') {
    $sql += @"
CREATE DATABASE IF NOT EXISTS $database CHARACTER SET utf8mb4;
GRANT SELECT, INSERT ON $database.* TO 'sukiri_app'@'localhost';
GRANT ALL PRIVILEGES ON $database.* TO 'sukiri_flyway'@'localhost' WITH GRANT OPTION;

"@
}

$askForPassword = $null -eq $env:MYSQL_PWD
if ($askForPassword) {
    $secure = Read-Host 'MySQL root password' -AsSecureString
    $env:MYSQL_PWD = (New-Object Net.NetworkCredential('', $secure)).Password
}
try {
    $sql | & $mysql --protocol=TCP --host=localhost --port=$Port --user=root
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
    $lines += "DEMO_DB_URL=jdbc:mysql://localhost:${Port}/sukiri_pos_demo?$options"
    $lines += "TEST_DB_URL=jdbc:mysql://localhost:${Port}/sukiri_pos_test?$options"
}
[IO.File]::WriteAllLines($envFile, [string[]]$lines)
Write-Host 'Databases are ready and .env was created.'
Write-Host 'The first login is admin, with BOOTSTRAP_ADMIN_PASSWORD from .env.'
