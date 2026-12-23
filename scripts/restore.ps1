<#
Restores a file made by backup.ps1 into an empty database. It never overwrites one that holds tables.
To practise, leave the database at sukiri_pos_restore. It needs the key file made by new-backup-key.ps1 and its password.
The key is only used here, and is not left on this computer.
#>
param(
    [Parameter(Mandatory)][string]$File,
    [Parameter(Mandatory)][string]$KeyFile,
    [securestring]$Password,
    [ValidatePattern('^[a-z_]+$')][string]$Database = 'sukiri_pos_restore',
    [string]$MysqlBin
)
$ErrorActionPreference = 'Stop'
. (Join-Path $PSScriptRoot 'common.ps1')
Add-Type -AssemblyName System.Security

# Opened first, so that a wrong password changes nothing
if (-not $Password) { $Password = Read-Host 'Password of the key file' -AsSecureString }
$key = New-Object Security.Cryptography.X509Certificates.X509Certificate2 ((Resolve-Path $KeyFile).ProviderPath, $Password)

# Reads the standard CMS format that backup.ps1 writes
function Read-Backup([string]$Path) {
    $base64 = [IO.File]::ReadAllText((Resolve-Path $Path).ProviderPath) -replace '-----(BEGIN|END) CMS-----', ''
    $message = New-Object Security.Cryptography.Pkcs.EnvelopedCms
    $message.Decode([Convert]::FromBase64String($base64))
    $message.Decrypt((New-Object Security.Cryptography.X509Certificates.X509Certificate2Collection $key))
    [Text.Encoding]::UTF8.GetString($message.ContentInfo.Content)
}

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
    [IO.File]::WriteAllBytes($zip, [Convert]::FromBase64String((Read-Backup $File)))
    Expand-Archive $zip $work

    $grants = Join-Path $work 'grants.sql'
    $renamed = [IO.File]::ReadAllLines($grants) | ForEach-Object { $_ -replace 'ON `[^`]+`\.', "ON ``$Database``." }
    [IO.File]::WriteAllLines($grants, [string[]]$renamed)
    foreach ($script in (Join-Path $work 'database.sql'), $grants) {
        Invoke-Owner @('--default-character-set=utf8mb4', $Database, '-e', "source $($script.Replace('\', '/'))")
    }
}
finally {
    Remove-Item -Recurse -Force $work
    $key.Dispose()
}

Write-Host "Restored into $Database. Compare these with what you expect:"
Invoke-Owner @($Database, '-t', '-e', @'
SELECT (SELECT COUNT(*) FROM orders) AS orders, (SELECT MAX(business_date) FROM orders) AS last_day_with_sales,
       (SELECT COUNT(*) FROM payment) AS payments, (SELECT SUM(amount) FROM payment) AS amount_paid
'@)
