<#
Saves the whole database as one encrypted file. Safe while tills are in use. Schedule it every night (NFR-05).
Restore it with restore.ps1.
#>
param(
    [Parameter(Mandatory)][string]$Folder,
    # From new-backup-key.ps1
    [Parameter(Mandatory)][string]$Thumbprint,
    [string]$Database = 'sukiri_pos',
    [ValidateRange(1, 3650)][int]$KeepDays = 30,
    [string]$MysqlBin
)
$ErrorActionPreference = 'Stop'
. (Join-Path $PSScriptRoot 'common.ps1')

$settings = Read-EnvFile
$port = Get-MysqlPort $settings
New-Item -ItemType Directory -Force $Folder | Out-Null
$work = Join-Path ([IO.Path]::GetTempPath()) ([guid]::NewGuid())
New-Item -ItemType Directory $work | Out-Null
try {
    $dump = Join-Path $work 'database.sql'
    Invoke-Mysql (Find-MysqlTool 'mysqldump' $MysqlBin) $settings.FLYWAY_USER $settings.FLYWAY_PASSWORD $port @(
        '--single-transaction', '--no-tablespaces', '--set-gtid-purged=OFF', '--default-character-set=utf8mb4', '--hex-blob',
        "--result-file=$dump", $Database)
    # mysqldump ends a complete file with this line.
    if ((Get-Content $dump -Tail 1) -notlike '-- Dump completed*') { throw 'The backup is not complete.' }

    # A dump holds no rights. Without them the application could read a restored database but not change it.
    $grants = Invoke-Mysql (Find-MysqlTool 'mysql' $MysqlBin) $settings.DB_USER $settings.DB_PASSWORD $port @('-N', '-B', '-e', 'SHOW GRANTS') |
        Where-Object { $_.Contains("ON ``$Database``.") } | ForEach-Object { "$_;" }
    if (-not $grants) { throw 'The rights of the application account were not found.' }
    [IO.File]::WriteAllLines((Join-Path $work 'grants.sql'), [string[]]$grants)

    $zip = Join-Path $work 'backup.zip'
    Compress-Archive -Path $dump, (Join-Path $work 'grants.sql') -DestinationPath $zip
    $file = Join-Path $Folder ("$Database-{0:yyyyMMdd-HHmmss}.backup" -f (Get-Date))
    # The standard CMS format, with AES-256
    Protect-CmsMessage -To $Thumbprint -Content ([Convert]::ToBase64String([IO.File]::ReadAllBytes($zip))) -OutFile "$file.part"
    Move-Item "$file.part" $file
}
finally { Remove-Item -Recurse -Force $work }

# Only after a new backup succeeded, and only files that this script made
Get-ChildItem $Folder -File -Filter "$Database-*.backup" |
    Where-Object { $_.Name -match '-\d{8}-\d{6}\.backup$' -and $_.LastWriteTime -lt (Get-Date).AddDays(-$KeepDays) } |
    Remove-Item
Write-Host "Saved $file"
