# ============================================================
# Empaqueta OKZO para Windows con jpackage (incluye su propio Java:
# quien lo instala no necesita tener Java ni Maven).
#
# Uso (PowerShell):   .\empaquetado\empaquetar.ps1 [-Version 1.0.0]
# Requisitos para construir: JDK 25 y Maven; para el instalador .exe, WiX Toolset 3.14
# (choco install wixtoolset). Sin WiX solo se genera el .zip portable.
# Deja en target\paquete\:
#   - OKZO-<version>-windows-instalador.exe   instalador (menú Inicio y acceso directo)
#   - OKZO-<version>-windows-portable.zip     portable: descomprimir y abrir OKZO\OKZO.exe
#
# Cada paquete lleva -Dokzo.paquete=<cuál es>: así OKZO sabe cómo actualizarse (core/actualizacion).
# -Dest y -SinCompilar (usa target\libs tal como está) son para probar la actualización.
#
# Los datos NO van en el paquete: cada equipo crea su base vacía en %USERPROFILE%\.okzo\datos\okzo.db
# la primera vez que abre OKZO (configuración inicial: se crea al jefe).
# ============================================================
param([string]$Version = "", [string]$Dest = "target\paquete", [switch]$SinCompilar)
$ErrorActionPreference = "Stop"
Set-Location (Join-Path $PSScriptRoot "..")

if ($Version -eq "") {
    $Version = (mvn -q help:evaluate "-Dexpression=project.version" -DforceStdout)
}
$Version = $Version.TrimStart("v")
# Módulos de Java que usa OKZO (calculados con jdeps) + idiomas (es-MX) y juegos de caracteres, y los certificados de
# Windows (jdk.crypto.mscapi): con algunos antivirus, sin ellos no se podrían buscar versiones nuevas
$Modulos = "java.base,java.desktop,java.logging,java.management,java.naming,java.prefs,java.scripting,java.security.jgss,java.sql,java.xml,java.xml.crypto,jdk.charsets,jdk.crypto.mscapi,jdk.jfr,jdk.localedata,jdk.unsupported,jdk.zipfs"
# Identificador fijo: permite que un instalador nuevo actualice al anterior en lugar de duplicarlo
$UpgradeUuid = "6f1c2b7e-4d3a-4e8b-9c51-0a7d2e6b8f13"

if (-not $SinCompilar) {
    mvn -q -DskipTests clean package
    if ($LASTEXITCODE -ne 0) { throw "Falló la compilación" }
    Copy-Item target\okzo.jar target\libs\
}
if (Test-Path $Dest) { Remove-Item -Recurse -Force $Dest }
New-Item -ItemType Directory -Force $Dest | Out-Null

$Comunes = @(
    "--name", "OKZO",
    "--app-version", $Version,
    "--vendor", "OKZO",
    "--description", "Punto de venta OKZO",
    "--icon", "empaquetado\iconos\okzo.ico",
    "--input", "target\libs",
    "--main-jar", "okzo.jar",
    "--main-class", "com.pos.app.Lanzador",
    "--java-options", "--enable-native-access=ALL-UNNAMED --sun-misc-unsafe-memory-access=allow",
    "--add-modules", $Modulos,
    "--jlink-options", "--strip-debug --no-header-files --no-man-pages",
    "--dest", $Dest
)

Write-Host "-> Imagen de la aplicacion (con Java incluido)..."
jpackage --type app-image @Comunes --java-options "-Dokzo.paquete=windows-portable"
if ($LASTEXITCODE -ne 0) { throw "Falló jpackage (app-image)" }

Write-Host "-> Portable .zip..."
Compress-Archive -Path "$Dest\OKZO" -DestinationPath "$Dest\OKZO-$Version-windows-portable.zip"

if (Get-Command candle.exe -ErrorAction SilentlyContinue) {
    Write-Host "-> Instalador .exe..."
    jpackage --type exe @Comunes --java-options "-Dokzo.paquete=windows-instalador" `
        --win-menu --win-menu-group "OKZO" --win-shortcut --win-shortcut-prompt `
        --win-dir-chooser --win-per-user-install --win-upgrade-uuid $UpgradeUuid
    if ($LASTEXITCODE -ne 0) { throw "Falló jpackage (exe)" }
    Move-Item "$Dest\OKZO-$Version.exe" "$Dest\OKZO-$Version-windows-instalador.exe"
} else {
    Write-Host "(sin WiX Toolset: se omite el instalador .exe; el .zip portable funciona igual)"
}

Remove-Item -Recurse -Force "$Dest\OKZO"
Get-ChildItem $Dest
