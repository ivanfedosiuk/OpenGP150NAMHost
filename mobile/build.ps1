$ErrorActionPreference='Stop'
$env:JAVA_HOME=(Get-ChildItem -Directory jdk-* | Select-Object -First 1).FullName
$env:PATH="$env:JAVA_HOME\bin;$env:PATH"
$bt=(Resolve-Path android-15).Path
$jar=(Resolve-Path android-35/android.jar).Path
Set-Location mobile
function CheckBuild {if($LASTEXITCODE -ne 0){throw "Build error $LASTEXITCODE"}}
javac -encoding UTF-8 -source 8 -target 8 -classpath $jar -d classes Main.java
CheckBuild
jar cf code.jar -C classes .
java -cp "$bt/lib/d8.jar" com.android.tools.r8.D8 --min-api 28 --lib $jar --output . code.jar
CheckBuild
& "$bt/aapt.exe" package -f -M AndroidManifest.xml -I $jar -S res -A assets -F base.apk
CheckBuild
& "$bt/aapt.exe" add base.apk classes.dex lib/arm64-v8a/libgp.so
CheckBuild
& "$bt/zipalign.exe" -f -P 16 4 base.apk aligned.apk
CheckBuild
if(!(Test-Path sign.jks)){
$p=[guid]::NewGuid().ToString()
Set-Content -NoNewline -LiteralPath pass.txt -Value $p
keytool -genkeypair -keystore sign.jks -alias loop -keyalg RSA -keysize 3072 -validity 10000 -dname "CN=Loop Studio" -storepass:file pass.txt -keypass:file pass.txt
CheckBuild
}
java -jar "$bt/lib/apksigner.jar" sign --ks sign.jks --ks-pass file:pass.txt --out signed.apk aligned.apk
CheckBuild
java -jar "$bt/lib/apksigner.jar" verify --verbose signed.apk
CheckBuild
& "$bt/aapt.exe" dump badging signed.apk | Select-String 'sdkVersion|package:|native-code|launchable'
Write-Host "Built mobile/signed.apk"





