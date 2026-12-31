param($sdk="D:\apkbuild\android-sdk")
$ErrorActionPreference="Stop"
Set-Location $PSScriptRoot
$b="$sdk\build-tools\34.0.0"
$j="$sdk\platforms\android-34\android.jar"
function Invoke-Checked { & $args[0] @($args | Select-Object -Skip 1)
 if ($LASTEXITCODE -ne 0) { throw "Build failed $($args[0])" } }
$dir="build"+[guid]::NewGuid().ToString("N").Substring(0,6)
New-Item -Type Directory "$dir\classes" | Out-Null
Invoke-Checked "$b\aapt.exe" package -f -m -M AndroidManifest.xml -S res -I $j -F "$dir\base.apk" -J $dir
Invoke-Checked javac -encoding UTF-8 -source 8 -target 8 -classpath $j -d "$dir\classes" Main.java Quick.java Engine.java "$dir\cn\local\procdesk\R.java"
Invoke-Checked jar cf "$dir\code.jar" -C "$dir\classes" .
Invoke-Checked "$b\d8.bat" --min-api 31 --lib $j --output $dir "$dir\code.jar"
Push-Location $dir
Invoke-Checked "$b\aapt.exe" add base.apk classes.dex
Invoke-Checked "$b\zipalign.exe" -f 4 base.apk aligned.apk
Pop-Location
if(!(Test-Path local.jks)){
 $pw=[guid]::NewGuid().ToString("N")
 Set-Content -Encoding Ascii signing.txt $pw
 Invoke-Checked keytool -genkeypair -keystore local.jks -storepass $pw -keypass $pw -alias local -keyalg RSA -keysize 3072 -validity 10000 -dname CN=ProcDesk
}
Invoke-Checked "$b\apksigner.bat" sign --ks local.jks --ks-pass file:signing.txt --out ProcDesk.apk "$dir\aligned.apk"
Invoke-Checked "$b\apksigner.bat" verify ProcDesk.apk
