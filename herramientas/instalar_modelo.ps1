<#
.SYNOPSIS
    Instala la app de depuración y copia model.litertlm al almacenamiento privado
    externo de la app, que es de donde CuentoInferenceManager lo lee.

.DESCRIPTION
    El modelo pesa ~2.5 GB, así que no viaja dentro del APK. Este script lo
    empuja con adb al directorio de archivos externos de la app. Al desinstalar
    la app ese directorio se borra, así que hay que volver a ejecutar el script.

.EXAMPLE
    .\herramientas\instalar_modelo.ps1

.EXAMPLE
    .\herramientas\instalar_modelo.ps1 -Serial emulator-5554
#>
param(
    [string]$Serial = "",
    [string]$Modelo = "model.litertlm"
)

$ErrorActionPreference = "Stop"

$raiz = Split-Path -Parent $PSScriptRoot
$paquete = "continental.valdez.miss_lia_v0"
$apk = Join-Path $raiz "app\build\outputs\apk\debug\app-debug.apk"
$modeloPath = Join-Path $raiz $Modelo

# Localiza adb con local.properties (sdk.dir) y, si no, confía en el PATH.
$adb = "adb"
$localProperties = Join-Path $raiz "local.properties"
if (Test-Path $localProperties) {
    $linea = Get-Content $localProperties |
        Where-Object { $_ -match '^\s*sdk\.dir\s*=' } |
        Select-Object -First 1
    if ($linea) {
        $sdk = ($linea -replace '^\s*sdk\.dir\s*=\s*', '').Trim()
        $sdk = $sdk -replace '\\(.)', '$1'
        $candidato = Join-Path $sdk "platform-tools\adb.exe"
        if (Test-Path $candidato) { $adb = $candidato }
    }
}

if (-not (Test-Path $modeloPath)) {
    throw "No se encontró $Modelo en $raiz."
}
if (-not (Test-Path $apk)) {
    throw "No se encontró $apk. Ejecuta .\gradlew.bat :app:assembleDebug primero."
}

$adbArgs = @()
if ($Serial) { $adbArgs += @("-s", $Serial) }

Write-Host "Instalando la app de depuración..."
& $adb @adbArgs install -r $apk
if ($LASTEXITCODE -ne 0) { throw "Falló la instalación del APK." }

$destino = "/sdcard/Android/data/$paquete/files"
Write-Host "Copiando $Modelo (2.5 GB, puede tardar varios minutos)..."
& $adb @adbArgs shell mkdir -p $destino
& $adb @adbArgs push $modeloPath "$destino/model.litertlm"
if ($LASTEXITCODE -ne 0) { throw "Falló la copia del modelo." }

& $adb @adbArgs shell ls -l $destino
Write-Host ""
Write-Host "Listo. Para ejecutar el auto-test y ver el resultado en Logcat:"
Write-Host "  & `"$adb`" shell am start -n $paquete/.MainActivity --ez litertlm_selftest true"
Write-Host "  & `"$adb`" logcat -s CuentoInferenceManager"
