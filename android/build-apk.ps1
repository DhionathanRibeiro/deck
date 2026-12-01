# Gera o APK do DECK sem Android Studio.
# Precisa de JAVA_HOME (JDK 17) e ANDROID_HOME (Android SDK). Para fixar caminhos só no seu PC,
# crie android\build.local.ps1 (fica fora do Git) definindo essas variáveis e, se quiser, $DeckTmp.
$ErrorActionPreference = 'Stop'
$DeckTmp = $null
$local = Join-Path $PSScriptRoot 'build.local.ps1'
if (Test-Path $local) { . $local }
if (-not $env:JAVA_HOME) { throw 'Defina JAVA_HOME apontando para um JDK 17.' }
$tmpArgs = @()
if ($DeckTmp) {
  New-Item -ItemType Directory -Force $DeckTmp | Out-Null
  # Vale para todo Java que o Gradle abrir; evita "Unable to establish loopback connection" no Windows
  $tmpArgs = @("-Djdk.net.unixdomain.tmpdir=$DeckTmp", "-Djava.io.tmpdir=$DeckTmp")
  $env:JAVA_TOOL_OPTIONS = $tmpArgs -join ' '
}
Set-Location $PSScriptRoot
[Environment]::CurrentDirectory = $PSScriptRoot

# Chama o wrapper do Gradle direto pelo Java.
$ErrorActionPreference = 'Continue'
& "$env:JAVA_HOME\bin\java.exe" @tmpArgs `
  '-Dorg.gradle.appname=gradlew' -classpath 'gradle\wrapper\gradle-wrapper.jar' `
  org.gradle.wrapper.GradleWrapperMain assembleRelease --console=plain 2>&1 | ForEach-Object { "$_" }
$code = $LASTEXITCODE
$ErrorActionPreference = 'Stop'
if ($code -ne 0) { throw 'Build do APK falhou' }

$apk = Get-ChildItem app\build\outputs\apk\release\*.apk | Select-Object -First 1
New-Item -ItemType Directory -Force ..\dist | Out-Null
Copy-Item $apk.FullName ..\dist\DECK.apk -Force
Write-Output "APK: $((Resolve-Path ..\dist\DECK.apk).Path)"
