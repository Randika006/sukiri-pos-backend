# Shared by the other scripts, which load it with a dot.

$envFile = Join-Path (Split-Path $PSScriptRoot -Parent) '.env'

# The newest MySQL 8 on this computer, unless another folder is given
function Find-MysqlTool([string]$Name, [string]$Folder) {
    if (-not $Folder) {
        $server = Get-ChildItem 'C:\Program Files\MySQL' -Directory -Filter 'MySQL Server 8*' -ErrorAction SilentlyContinue |
            Sort-Object { [version]($_.Name -replace '[^\d.]', '') } | Select-Object -Last 1
        if (-not $server) { throw 'MySQL 8 was not found. Pass its bin folder with -MysqlBin.' }
        $Folder = Join-Path $server.FullName 'bin'
    }
    $tool = Join-Path $Folder "$Name.exe"
    if (-not (Test-Path $tool)) { throw "$tool was not found." }
    $tool
}

function Read-EnvFile {
    if (-not (Test-Path $envFile)) { throw 'There is no .env. Run scripts\setup-db.ps1 first.' }
    $values = @{}
    foreach ($line in [IO.File]::ReadAllLines($envFile)) {
        if ($line -match '^\s*([A-Z_]+)\s*=(.*)$') { $values[$Matches[1]] = $Matches[2].Trim() }
    }
    $values
}

function Get-MysqlPort($Settings) {
    if ("$($Settings.DB_URL)$($Settings.DEMO_DB_URL)" -match 'localhost:(\d+)/') { $Matches[1] } else { '3306' }
}

# Runs a MySQL tool. The password goes through the environment, so it never shows in the list of running programs.
function Invoke-Mysql([string]$Tool, [string]$User, [string]$Password, [string]$Port, [string[]]$Arguments) {
    $env:MYSQL_PWD = $Password
    try {
        & $Tool --no-defaults --protocol=TCP --host=localhost "--port=$Port" "--user=$User" @Arguments
        if ($LASTEXITCODE -ne 0) { throw 'MySQL reported an error.' }
    }
    finally { Remove-Item Env:MYSQL_PWD -ErrorAction SilentlyContinue }
}
