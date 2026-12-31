# Package prebuilt application outputs only. Never recurse through a checkout or a database.
$ErrorActionPreference = 'Stop'
$root = Split-Path -Parent $PSScriptRoot
$output = Join-Path $root 'target\release'
New-Item -ItemType Directory -Path $output -Force | Out-Null
$jar = @(Get-Item "$root\server\target\server-*.jar")
if ($jar.Count -ne 1 -or !(Test-Path "$root\web\dist\index.html")) {
    throw 'Build the Java and web outputs before packaging.'
}
$entries = @(
    'scripts\gitimpact.ps1',
    'scripts\SetupDatabase.java',
    'examples\CreateDemo.java',
    'cli\target\gitimpact.jar',
    "server\target\$($jar[0].Name)",
    'docs\WINDOWS.md',
    'benchmarks\results.csv'
)
$entries += Get-ChildItem "$root\web\dist" -File -Recurse | ForEach-Object {
    $_.FullName.Substring($root.Length + 1)
}
Add-Type -AssemblyName System.IO.Compression.FileSystem
$zip = Join-Path $output 'GitImpact-windows-x64.zip'
$temp = Join-Path $output ([guid]::NewGuid().ToString('N') + '.zip')
$archive = [IO.Compression.ZipFile]::Open($temp, [IO.Compression.ZipArchiveMode]::Create)
try {
    foreach ($entry in $entries) {
        $name = if ($entry -eq 'docs\WINDOWS.md') {'START-HERE.md'} else {$entry.Replace('\','/')}
        [IO.Compression.ZipFileExtensions]::CreateEntryFromFile($archive, (Join-Path $root $entry), $name) | Out-Null
    }
} finally { $archive.Dispose() }
Copy-Item -LiteralPath $temp -Destination $zip -Force
Remove-Item -LiteralPath $temp
$hash = (Get-FileHash -LiteralPath $zip -Algorithm SHA256).Hash
"$hash  GitImpact-windows-x64.zip" | Set-Content -Encoding ASCII -LiteralPath "$zip.sha256"
Write-Output "$zip  SHA256 $hash"
