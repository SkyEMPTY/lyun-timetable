$ErrorActionPreference = "Stop"

$root = Split-Path -Parent $MyInvocation.MyCommand.Path
$app = Join-Path $root "app"
$build = Join-Path $root "build"
$dist = Join-Path $root "dist"
$libs = Join-Path $root "libs"
$assets = Join-Path $root "assets"
$tools = "C:\Users\ASUS\Desktop\dsh\toolchain"
$jdk = Join-Path $tools "jdk17"
$sdk = Join-Path $tools "sdk"
$bt = Join-Path $sdk "build-tools\35.0.0"
$androidJar = Join-Path $sdk "platforms\android-35\android.jar"
$env:JAVA_HOME = $jdk
$env:Path = "$jdk\bin;$env:Path"

if (-not (Test-Path $androidJar)) { throw "android.jar not found: $androidJar" }
if (Test-Path $build) { Remove-Item $build -Recurse -Force }
New-Item -ItemType Directory -Force -Path $build, (Join-Path $build "gen"), (Join-Path $build "classes"), (Join-Path $build "dex"), $dist | Out-Null

Write-Host "[1/7] aapt2 compile"
& "$bt\aapt2.exe" compile --dir "$app\res" -o "$build\res.zip"
if ($LASTEXITCODE -ne 0) { throw "aapt2 compile failed" }

Write-Host "[2/7] aapt2 link"
& "$bt\aapt2.exe" link -o "$build\base.apk" -I $androidJar `
    --manifest "$app\AndroidManifest.xml" --java "$build\gen" `
    --min-sdk-version 26 --target-sdk-version 35 `
    --version-code 117 --version-name "2.2.1" --auto-add-overlay `
    -A "$assets" "$build\res.zip"
if ($LASTEXITCODE -ne 0) { throw "aapt2 link failed" }

Write-Host "[3/7] javac"
$sources = Get-ChildItem "$app\src" -Recurse -Filter "*.java" | ForEach-Object { $_.FullName }
$rjava = Get-ChildItem "$build\gen" -Recurse -Filter "R.java" | Select-Object -First 1
if (-not $rjava) { throw "R.java not generated" }
$argfile = Join-Path $build "sources.txt"
$all = @($sources) + @($rjava.FullName)
$all | ForEach-Object { '"' + ($_ -replace '\\', '/') + '"' } | Set-Content $argfile -Encoding ASCII
$libJars = @()
if (Test-Path $libs) {
    $libJars = @(Get-ChildItem $libs -Filter *.jar | ForEach-Object { $_.FullName })
}
$classpath = $androidJar
foreach ($jar in $libJars) { $classpath += ";" + $jar }
$javacLog = Join-Path $build "javac.log"
$oldEap = $ErrorActionPreference
$ErrorActionPreference = "Continue"
& "$jdk\bin\javac.exe" -encoding UTF-8 -source 8 -target 8 -Xlint:-options `
    -classpath $classpath -d "$build\classes" "@$argfile" 2> $javacLog
$javacExit = $LASTEXITCODE
$ErrorActionPreference = $oldEap
if ($javacExit -ne 0) {
    Get-Content $javacLog -ErrorAction SilentlyContinue
    throw "javac failed"
}

Write-Host "[4/7] dex"
& "$jdk\bin\jar.exe" --create --file "$build\classes.jar" -C "$build\classes" .
if ($LASTEXITCODE -ne 0) { throw "jar failed" }
$d8Inputs = @("$build\classes.jar") + $libJars
& "$bt\d8.bat" --lib $androidJar --min-api 26 --output "$build\dex" @d8Inputs
if ($LASTEXITCODE -ne 0) { throw "d8 failed" }

Write-Host "[5/7] package"
Copy-Item "$build\base.apk" "$build\unsigned.apk" -Force
& "$jdk\bin\jar.exe" --update --file "$build\unsigned.apk" -C "$build\dex" classes.dex
if ($LASTEXITCODE -ne 0) { throw "adding classes.dex failed" }
& "$bt\zipalign.exe" -p -f 4 "$build\unsigned.apk" "$build\aligned.apk"
if ($LASTEXITCODE -ne 0) { throw "zipalign failed" }

Write-Host "[6/7] sign"
$ks = Join-Path $root "keystore.jks"
if (-not (Test-Path $ks)) {
    & "$jdk\bin\keytool.exe" -genkeypair -keystore $ks -alias lyun -keyalg RSA -keysize 2048 `
        -validity 10000 -storepass lyun2026 -keypass lyun2026 `
        -dname "CN=LYUN Timetable, OU=Student Project, O=LYUN, L=Longyan, ST=Fujian, C=CN"
    if ($LASTEXITCODE -ne 0) { throw "keytool failed" }
}
$apk = Join-Path $dist "LYUN-Timetable-v2.2.1.apk"
& "$bt\apksigner.bat" sign --ks $ks --ks-key-alias lyun --ks-pass pass:lyun2026 `
    --key-pass pass:lyun2026 --out $apk "$build\aligned.apk"
if ($LASTEXITCODE -ne 0) { throw "apksigner failed" }

Write-Host "[7/7] verify"
& "$bt\apksigner.bat" verify --print-certs $apk | Select-Object -First 6
$hash = (Get-FileHash $apk -Algorithm SHA256).Hash
$size = [Math]::Round((Get-Item $apk).Length / 1MB, 2)
Write-Host "APK: $apk"
Write-Host "Size: $size MB"
Write-Host "SHA256: $hash"
if ($args -contains "-Install") {
    $adb = Join-Path $sdk "platform-tools\adb.exe"
    if (-not (Test-Path $adb)) { $adb = "E:\MuMu Player 12\shell\adb.exe" }
    & $adb -s 127.0.0.1:16384 install -r $apk
}
