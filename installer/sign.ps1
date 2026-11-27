param([Parameter(Mandatory)][ValidatePattern('^[0-9a-fA-F]{40}$')][string]$Thumbprint)
$ErrorActionPreference='Stop'
$root=Split-Path $PSScriptRoot
$tool=(Get-Command signtool.exe -ErrorAction SilentlyContinue).Source
if (!$tool) {
    $kit=Join-Path ${env:ProgramFiles(x86)} 'Windows Kits\10\bin'
    $tool=Get-ChildItem $kit -Filter signtool.exe -Recurse | Where-Object { $_.Directory.Name -eq 'x64' } |
        Sort-Object FullName -Descending | Select-Object -First 1 -ExpandProperty FullName
}
if (!$tool) {throw 'Windows SDK SignTool is required.'}
foreach ($file in 'LV-VPN.exe','LV-VPN-Setup.exe') {
    $path=Join-Path "$root/dist" $file
    & $tool sign /sha1 $Thumbprint /fd SHA256 /tr http://timestamp.digicert.com /td SHA256 $path
    if ($LASTEXITCODE) {throw "Signing failed: $file"}
    & $tool verify /pa /all $path
    if ($LASTEXITCODE) {throw "Untrusted signature: $file"}
}
