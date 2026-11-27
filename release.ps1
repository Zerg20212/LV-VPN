$ErrorActionPreference = 'Stop'
Add-Type -AssemblyName System.IO.Compression.FileSystem
$releaseDir = [IO.Directory]::CreateDirectory((Join-Path $PSScriptRoot 'Релизы')).FullName
$distDir = (Resolve-Path (Join-Path $PSScriptRoot 'dist')).Path
foreach ($required in 'LV-VPN.exe','core/xray.exe','core/wintun.dll') {
    if (!(Test-Path -LiteralPath (Join-Path $distDir $required) -PathType Leaf)) { throw "Missing $required" }
}

$prefix = 'LV-VPN-Windows-x64-'
$pending = Join-Path $releaseDir ([guid]::NewGuid().ToString() + '.tmp')
try {
    $archive = [IO.Compression.ZipFile]::Open($pending, 'Create')
    try {
        foreach ($file in Get-ChildItem -LiteralPath $distDir -Recurse -File) {
            $relative = $file.FullName.Substring($distDir.Length + 1).Replace('\','/')
            if ($relative -eq 'LV-VPN-Studio.exe') { continue }
            [void][IO.Compression.ZipFileExtensions]::CreateEntryFromFile($archive, $file.FullName, "LV-VPN/$relative")
        }
    } finally { $archive.Dispose() }

    $latest = Get-ChildItem -LiteralPath $releaseDir -File | ForEach-Object {
        if ($_.Name -match '^LV-VPN-Windows-x64-(\d+\.\d+\.\d+)\.zip$') { [version]$Matches[1] }
    } | Sort-Object -Descending | Select-Object -First 1
    $next = if ($latest) { [version]::new($latest.Major,$latest.Minor,($latest.Build+1)) } else { [version]'1.0.0' }
    while ($true) {
        $target = Join-Path $releaseDir "$prefix$next.zip"
        try { [IO.File]::Move($pending,$target); break }
        catch [IO.IOException] {
            if (![IO.File]::Exists($target)) { throw }
            $next = [version]::new($next.Major,$next.Minor,($next.Build+1))
        }
    }
    Write-Output $target
} finally { if ([IO.File]::Exists($pending)) { [IO.File]::Delete($pending) } }
