<#
Restores a file made by backup.ps1 into an empty database. It never overwrites one that holds tables.
To practise, leave the database at sukiri_pos_restore. The backup key must be on this computer: to add it, open the key
file and enter its password.
#>
param(
    [Parameter(Mandatory)][string]$File,
    [ValidatePattern('^[a-z_]+$')][string]$Database = 'sukiri_pos_restore',
    [string]$MysqlBin
)
$ErrorActionPreference = 'Stop'
. (Join-Path $PSScriptRoot 'common.ps1')

$settings = Read-EnvFile
$port = Get-MysqlPort $settings
$mysql = Find-MysqlTool 'mysql' $MysqlBin
function Invoke-Owner([string[]]$Arguments) {
    Invoke-Mysql $mysql $settings.FLYWAY_USER $settings.FLYWAY_PASSWORD $port $Arguments
}

$tables = Invoke-Owner @('-N', '-B', '-e', "SELECT COUNT(*) FROM information_schema.tables WHERE table_schema = '$Database'")
if ($tables -ne '0') { throw "$Database is not empty. Nothing was changed." }

$work = Join-Path ([IO.Path]::GetTempPath()) ([guid]::NewGuid())
New-Item -ItemType Directory $work | Out-Null
try {
    $zip = Join-Path $work 'backup.zip'
    [IO.File]::WriteAllBytes($zip, [Convert]::FromBase64String((Unprotect-CmsMessage -Path $File)))
    Expand-Archive $zip $work

    $grants = Join-Path $work 'grants.sql'
    $renamed = [IO.File]::ReadAllLines($grants) | ForEach-Object { $_ -replace 'ON `[^`]+`\.', "ON ``$Database``." }
    [IO.File]::WriteAllLines($grants, [string[]]$renamed)
    foreach ($script in (Join-Path $work 'database.sql'), $grants) {
        Invoke-Owner @('--default-character-set=utf8mb4', $Database, '-e', "source $($script.Replace('\', '/'))")
    }
}
finally { Remove-Item -Recurse -Force $work }

Write-Host "Restored into $Database. Compare these with what you expect:"
Invoke-Owner @($Database, '-t', '-e', @'
SELECT (SELECT COUNT(*) FROM orders) AS orders, (SELECT MAX(business_date) FROM orders) AS last_day_with_sales,
       (SELECT COUNT(*) FROM payment) AS payments, (SELECT SUM(amount) FROM payment) AS amount_paid
'@)
