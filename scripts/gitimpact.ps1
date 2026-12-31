# Native Windows launcher. The database and credentials stay out of the import mount.
[CmdletBinding()]
param(
    [ValidateSet('start', 'stop', 'status')][string]$Action = 'start',
    [switch]$Build
)
$ErrorActionPreference = 'Stop'
$project = Split-Path -Parent $PSScriptRoot
$runtime = Join-Path $project '.gitimpact-runtime'
$bin = Join-Path $runtime 'pgsql16\bin'
$data = Join-Path $runtime 'data'
$ctl = Join-Path $bin 'pg_ctl.exe'
$state = Join-Path $runtime 'server.json'
$url = 'http://127.0.0.1:8080'
$pgPort = 55432

function Test-LocalPostgres {
    if (!(Test-Path -LiteralPath $ctl) -or !(Test-Path -LiteralPath "$data\PG_VERSION")) {return $false}
    & $ctl -D $data status | Out-Null
    return $LASTEXITCODE -eq 0
}

function Get-LocalServer {
    if (!(Test-Path -LiteralPath $state)) {return}
    $saved = Get-Content -LiteralPath $state -Raw | ConvertFrom-Json
    $process = Get-CimInstance Win32_Process -Filter ("ProcessId = " + [int]$saved.pid)
    if ($process.Name -eq 'java.exe' -and $process.CommandLine.Contains("-Dgitimpact.launch=$($saved.token)")) {
        return $process.ProcessId
    }
}

function Assert-PortAvailable([int]$Port) {
    $listeners = [Net.NetworkInformation.IPGlobalProperties]::GetIPGlobalProperties().GetActiveTcpListeners()
    if ($Port -in $listeners.Port) {throw "TCP port $Port is occupied. Close the conflicting service first."}
}

function Get-DatabaseSecret([string]$Name) {
    $file = Join-Path $runtime "$Name.dpapi"
    if (!(Test-Path -LiteralPath $file)) {
        if (Test-Path -LiteralPath "$data\PG_VERSION") {throw "Missing credential file $file for the existing database."}
        $bytes = New-Object byte[] 32
        $rng = [Security.Cryptography.RandomNumberGenerator]::Create()
        try { $rng.GetBytes($bytes) } finally { $rng.Dispose() }
        $value = [BitConverter]::ToString($bytes).Replace('-', '')
        ConvertTo-SecureString $value -AsPlainText -Force | ConvertFrom-SecureString | Set-Content -LiteralPath $file
    }
    $secret = Get-Content -LiteralPath $file | ConvertTo-SecureString
    return [Net.NetworkCredential]::new('', $secret).Password
}

function Install-LocalPostgres {
    $pkg = Join-Path $runtime 'pg16.jar'
    $target = Join-Path $runtime 'pgsql16'
    $artifact = 'embedded-postgres-binaries-windows-amd64'
    $version = '16.16.0'
    $digest = 'F9244F7A47415F8B777B6113B59209033DE598965340926D992A70DCF3F557AD'
    if (!(Test-Path -LiteralPath $pkg) -or (Get-FileHash $pkg -Algorithm SHA256).Hash -ne $digest) {
        $uri = "https://repo.maven.apache.org/maven2/io/zonky/test/postgres/$artifact/$version/$artifact-$version.jar"
        Invoke-WebRequest -Uri $uri -UseBasicParsing -OutFile $pkg
    }
    if ((Get-FileHash $pkg -Algorithm SHA256).Hash -ne $digest) {throw 'PostgreSQL download failed its checksum.'}
    New-Item -ItemType Directory -Force -Path $target | Out-Null
    tar.exe -xf $pkg -C $runtime postgres-windows-x86_64.txz
    if ($LASTEXITCODE) {throw 'Cannot read PostgreSQL archive.'}
    tar.exe -xf "$runtime\postgres-windows-x86_64.txz" -C $target
    if ($LASTEXITCODE) {throw 'Cannot extract PostgreSQL binaries.'}
}

function Start-LocalDatabase([string]$Jar) {
    if (!(Test-Path -LiteralPath $ctl)) {Install-LocalPostgres}
    $admin = Get-DatabaseSecret 'admin'
    if (!(Test-Path -LiteralPath "$data\PG_VERSION")) {
        $pwfile = [IO.Path]::GetTempFileName()
        try {
            [IO.File]::WriteAllText($pwfile, $admin, [Text.Encoding]::ASCII)
            & "$bin\initdb.exe" -D $data -U gitimpact_admin --auth=scram-sha-256 --encoding=UTF8 --locale=C "--pwfile=$pwfile"
            if ($LASTEXITCODE) {throw 'Unable to initialize PostgreSQL.'}
        } finally {
            Remove-Item -LiteralPath $pwfile -ErrorAction SilentlyContinue
        }
    }
    if (!(Test-LocalPostgres)) {
        Assert-PortAvailable $pgPort
        & $ctl -D $data -l "$runtime\postgres.log" -o "-h 127.0.0.1 -p $pgPort" -w start
        if ($LASTEXITCODE) {throw "Check $runtime\postgres.log"}
    }
    $driver = Join-Path $runtime 'jdbc.jar'
    Add-Type -AssemblyName System.IO.Compression.FileSystem
    $archive = [IO.Compression.ZipFile]::OpenRead($Jar)
    try {
        $entry = $archive.Entries | Where-Object {$_.FullName -like 'BOOT-INF/lib/postgresql-*.jar'}
        [IO.Compression.ZipFileExtensions]::ExtractToFile($entry, $driver, $true)
    } finally { $archive.Dispose() }
    try {
        $env:GITIMPACT_BOOTSTRAP_PASSWORD = $admin
        java -cp $driver "$PSScriptRoot\SetupDatabase.java"
        if ($LASTEXITCODE) {throw 'Cannot prepare the GitImpact database.'}
    } finally { $env:GITIMPACT_BOOTSTRAP_PASSWORD = $null }
}

function Start-LocalServer([string]$Jar) {
    $token = [guid]::NewGuid().ToString('N')
    $java = (Get-Command java.exe).Source
    $argsList = @("-Dgitimpact.launch=$token", '-jar', ('"' + $Jar + '"'))
    $app = Start-Process -FilePath $java -ArgumentList $argsList -WorkingDirectory $project -WindowStyle Hidden -PassThru -RedirectStandardOutput "$runtime\server.log" -RedirectStandardError "$runtime\server.err.log"
    @{pid=$app.Id; token=$token} | ConvertTo-Json | Set-Content -LiteralPath $state
    foreach ($attempt in 1..50) {
        if ($app.HasExited) {break}
        try {
            $snapshot = Invoke-RestMethod "$url/api/snapshot" -TimeoutSec 2
            if ($null -ne $snapshot.meta) {Write-Output "GitImpact ready at $url/"; return}
        } catch { Start-Sleep -Milliseconds 500 }
    }
    throw "Server startup failed. Check $runtime\server.log and server.err.log."
}

Push-Location -LiteralPath $project
$vars = @('DB_USER','DB_PASSWORD','DB_URL','GITIMPACT_IMPORT_ROOT','SERVER_ADDRESS','SERVER_PORT','GITIMPACT_BOOTSTRAP_PASSWORD')
$prior = @{}
foreach ($name in $vars) { $prior[$name] = [Environment]::GetEnvironmentVariable($name) }
try {
    $serverId = Get-LocalServer
    if ($Action -eq 'status') {
        Write-Output "GitImpact running: $([bool]$serverId). PostgreSQL running: $(Test-LocalPostgres)."
        if ($serverId) {Invoke-RestMethod "$url/api/snapshot" -TimeoutSec 5 | ConvertTo-Json}
        return
    }
    if ($Action -eq 'stop') {
        if ($serverId) {Stop-Process -Id $serverId -ErrorAction Stop; Wait-Process -Id $serverId -Timeout 10 -ErrorAction SilentlyContinue}
        if (Test-LocalPostgres) {
            & $ctl -D $data -m fast -w stop
            if ($LASTEXITCODE) {throw 'PostgreSQL shutdown failed.'}
        }
        Write-Output 'Local GitImpact stopped. Saved data retained.'
        return
    }
    if ($serverId) {
        if ($Build) {throw 'Stop GitImpact before rebuilding.'}
        Invoke-RestMethod "$url/api/snapshot" -TimeoutSec 5 | Out-Null
        Write-Output "GitImpact already running at $url/"
        return
    }
    Assert-PortAvailable 8080
    if ($Build -or !(Test-Path 'server/target/server-*.jar') -or !(Test-Path 'cli/target/gitimpact.jar')) {
        mvn.cmd -B -ntp clean verify
        if ($LASTEXITCODE) {throw 'Java verification failed.'}
    }
    if ($Build -or !(Test-Path 'web/dist/index.html')) {
        npm.cmd --prefix web ci --no-fund --no-audit
        if ($LASTEXITCODE) {throw 'Frontend dependencies failed to install.'}
        npm.cmd --prefix web run build
        if ($LASTEXITCODE) {throw 'Dashboard build failed.'}
    }
    $jar = (Get-Item 'server/target/server-*.jar').FullName
    if (@($jar).Count -ne 1) {throw 'Expected exactly one server JAR. Use start -Build.'}
    New-Item -ItemType Directory -Force -Path $runtime | Out-Null
    if (!$env:GITIMPACT_IMPORT_ROOT) {
        $env:GITIMPACT_IMPORT_ROOT = Join-Path $project '.gitimpact-local'
        New-Item -ItemType Directory -Force -Path $env:GITIMPACT_IMPORT_ROOT | Out-Null
        if (!(Test-Path '.gitimpact-local/demo')) {
            java -cp cli/target/gitimpact.jar examples/CreateDemo.java .gitimpact-local/demo
            if ($LASTEXITCODE) {throw 'Unable to generate demo.'}
        }
    }
    $env:SERVER_ADDRESS = '127.0.0.1'
    $env:SERVER_PORT = '8080'
    $env:DB_USER = 'gitimpact'
    $env:DB_URL = "jdbc:postgresql://127.0.0.1:$pgPort/gitimpact"
    $env:DB_PASSWORD = Get-DatabaseSecret 'app'
    Start-LocalDatabase $jar
    Start-LocalServer $jar
} finally {
    foreach ($name in $vars) { [Environment]::SetEnvironmentVariable($name, $prior[$name]) }
    Pop-Location
}
