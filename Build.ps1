$ErrorActionPreference="Stop"
Set-Location $PSScriptRoot
New-Item -ItemType Directory -Force mobile/obj,mobile/classes,mobile/lib/arm64-v8a | Out-Null
if(!(Test-Path nam/NAM/dsp.h)){
 curl.exe -fLsS https://codeload.github.com/sdatkinson/NeuralAmpModelerCore/zip/98e6836298529c130241c3a54fc990a2c841f3ec -o nam.zip
 if($LASTEXITCODE){throw "NAM download failed"}
 tar.exe -xf nam.zip
 Rename-Item NeuralAmpModelerCore-98e6836298529c130241c3a54fc990a2c841f3ec nam
}
if(!(Test-Path eigen-bc3b39870ecb690a623a3f49149a358b95c5781d/Eigen/Core)){
 curl.exe -fLsS https://gitlab.com/libeigen/eigen/-/archive/bc3b39870ecb690a623a3f49149a358b95c5781d/eigen.zip -o eigen.zip
 if($LASTEXITCODE){throw "Eigen download failed"}
 tar.exe -xf eigen.zip
}
./mobile/compile.ps1
./mobile/link.ps1
if($LASTEXITCODE){throw "Link failed"}
./mobile/build.ps1
