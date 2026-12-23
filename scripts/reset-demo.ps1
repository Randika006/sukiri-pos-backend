<#
Empties the demo database, so that the next start with the demo profile fills it again. Stop the API first.
Only sukiri_pos_demo is touched. Real work is in another database.
#>
param([string]$MysqlBin)
$ErrorActionPreference = 'Stop'
. (Join-Path $PSScriptRoot 'common.ps1')

$settings = Read-EnvFile
$sql = 'DROP DATABASE IF EXISTS sukiri_pos_demo; CREATE DATABASE sukiri_pos_demo CHARACTER SET utf8mb4;'
Invoke-Mysql (Find-MysqlTool 'mysql' $MysqlBin) $settings.FLYWAY_USER $settings.FLYWAY_PASSWORD (Get-MysqlPort $settings) @('-e', $sql)
Write-Host 'The demo database is empty. Start the API with the profiles dev,demo to fill it.'
