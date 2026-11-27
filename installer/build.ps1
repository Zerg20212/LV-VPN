$ErrorActionPreference='Stop'
$root=Split-Path $PSScriptRoot
$csc=Join-Path $env:WINDIR 'Microsoft.NET/Framework64/v4.0.30319/csc.exe'
& $csc /nologo /target:winexe /platform:x64 /optimize+ "/win32icon:$root\assets\lv-vpn.ico" "/win32manifest:$PSScriptRoot\setup.manifest" "/out:$root\dist\LV-VPN-Setup.exe" /r:System.IO.Compression.dll /r:System.IO.Compression.FileSystem.dll /r:System.Web.Extensions.dll /r:Microsoft.CSharp.dll "$PSScriptRoot\Setup.cs"
if($LASTEXITCODE){throw 'Windows setup compilation failed'}
