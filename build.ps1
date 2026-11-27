param(
    [string]$QtBin = "$PSScriptRoot/.buildtools/Qt/6.8.3/mingw_64/bin",
    [string]$MingwBin = "$PSScriptRoot/.buildtools/Qt/Tools/mingw1310_64/bin",
    [string]$XrayExe = "$env:LOCALAPPDATA/HappBackground/core/xray.exe",
    [string]$WintunDir = "$env:ProgramFiles/FlyFrogLLC/Happ/core"
)
$ErrorActionPreference = 'Stop'
Set-Location $PSScriptRoot
$qt = (Resolve-Path $QtBin).Path
$gcc = (Resolve-Path $MingwBin).Path
$env:Path = "$gcc;$qt;$env:Path"
$build = New-Item -Force -ItemType Directory .build
$dist = New-Item -Force -ItemType Directory dist
Push-Location $build
try {
    & "$qt/qmake.exe" ../lv.pro
    if ($LASTEXITCODE) {throw 'qmake failed'}
    & "$gcc/mingw32-make.exe" -j4
    if ($LASTEXITCODE) {throw 'Compilation failed'}
    Copy-Item release/LV-VPN.exe $dist -Force
} finally {Pop-Location}
$qml = New-Item -Force -ItemType Directory .build/deployqml
Copy-Item qml/Client.qml,qml/Dark.qml $qml -Force
& "$qt/windeployqt.exe" --release --compiler-runtime --qmldir $qml "$dist/LV-VPN.exe"
if ($LASTEXITCODE) {throw 'Qt deployment failed'}
$core=New-Item -Force -ItemType Directory "$dist/core"
$xray=$XrayExe
if (!(Test-Path $xray)) {throw 'Xray 26.11.9 is required'}
Copy-Item $xray $core -Force
$happ=$WintunDir
foreach ($file in 'wintun.dll','LICENSE','LICENSE-Wintun') {Copy-Item (Join-Path $happ $file) $core -Force}
& (Join-Path $PSScriptRoot 'installer/build.ps1')
if ($env:LVVPN_SIGNING_THUMBPRINT) {
    & (Join-Path $PSScriptRoot 'installer/sign.ps1') -Thumbprint $env:LVVPN_SIGNING_THUMBPRINT
}
& (Join-Path $PSScriptRoot 'release.ps1')
