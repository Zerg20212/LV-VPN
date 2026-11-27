$ErrorActionPreference='Stop'
$dir=[IO.Directory]::CreateDirectory((Join-Path $PSScriptRoot 'app/libs')).FullName
$aar=Join-Path $dir 'libv2ray.aar'
$sha='7d428665a2c56f6f9beefe3b18e785af1100cc0dc1da39fbfc0691bff7526859'
if ((Test-Path $aar) -and (Get-FileHash $aar).Hash -eq $sha) {return}
$temp=Join-Path $dir ([guid]::NewGuid().ToString()+'.tmp')
try {
    Invoke-WebRequest -UseBasicParsing -Uri 'https://github.com/2dust/AndroidLibXrayLite/releases/download/v26.11.26/libv2ray.aar' -OutFile $temp
    if ((Get-FileHash $temp).Hash -ne $sha) {throw 'Android core checksum mismatch'}
    Copy-Item -LiteralPath $temp -Destination $aar -Force
} finally {if ([IO.File]::Exists($temp)) {[IO.File]::Delete($temp)}}
