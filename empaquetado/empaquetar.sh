#!/usr/bin/env bash
# ============================================================
# Empaqueta OKZO para Linux con jpackage (incluye su propio Java:
# quien lo instala no necesita tener Java ni Maven).
#
# Uso:   empaquetado/empaquetar.sh [version]      (por defecto la del pom.xml)
# Deja en target/paquete/:
#   - OKZO-<version>-linux.tar.gz   portable: descomprimir y abrir OKZO/bin/OKZO
#   - okzo_<version>_amd64.deb      instalador para Ubuntu/Debian/Mint (si hay dpkg-deb)
#
# Cada paquete lleva -Dokzo.paquete=<cuál es>: así OKZO sabe cómo actualizarse (core/actualizacion).
# Variables, solo para probar la actualización: DEST (otra carpeta) y SIN_COMPILAR=si (usa target/libs tal como está).
#
# Los datos NO van en el paquete: cada equipo crea su base vacía en ~/.okzo/datos/okzo.db
# la primera vez que abre OKZO (configuración inicial: se crea al jefe).
# ============================================================
set -euo pipefail
cd "$(dirname "$0")/.."

VERSION="${1:-$(mvn -q help:evaluate -Dexpression=project.version -DforceStdout)}"
VERSION="${VERSION#v}"
DEST="${DEST:-target/paquete}"
# Módulos de Java que usa OKZO (calculados con jdeps) + idiomas (es-MX) y juegos de caracteres
MODULOS=java.base,java.desktop,java.logging,java.management,java.naming,java.prefs,java.scripting,java.security.jgss,java.sql,java.xml,java.xml.crypto,jdk.charsets,jdk.jfr,jdk.localedata,jdk.unsupported,jdk.zipfs

if [ "${SIN_COMPILAR:-no}" != "si" ]; then
  mvn -q -DskipTests clean package
  cp target/okzo.jar target/libs/
fi
rm -rf "$DEST"
mkdir -p "$DEST"

comunes=(
  --name OKZO
  --app-version "$VERSION"
  --vendor "OKZO"
  --description "Punto de venta OKZO"
  --input target/libs
  --main-jar okzo.jar
  --main-class com.pos.app.Lanzador
  --icon empaquetado/iconos/okzo.png
  --java-options "--enable-native-access=ALL-UNNAMED --sun-misc-unsafe-memory-access=allow"
  --add-modules "$MODULOS"
  --jlink-options "--strip-debug --no-header-files --no-man-pages"
  --dest "$DEST"
)

echo "→ Imagen de la aplicación (con Java incluido)…"
jpackage --type app-image "${comunes[@]}" --java-options "-Dokzo.paquete=linux-portable"

echo "→ Portable .tar.gz…"
tar -C "$DEST" -czf "$DEST/OKZO-$VERSION-linux.tar.gz" OKZO

if command -v dpkg-deb >/dev/null && command -v fakeroot >/dev/null; then
  echo "→ Instalador .deb…"
  jpackage --type deb "${comunes[@]}" --java-options "-Dokzo.paquete=linux-deb" \
    --linux-package-name okzo --linux-shortcut --linux-menu-group "Office" --linux-app-category office \
    --linux-deb-maintainer "okzo@localhost"
else
  echo "(sin dpkg-deb/fakeroot: se omite el .deb; el .tar.gz sirve en cualquier distribución)"
fi

rm -rf "$DEST/OKZO"
ls -lh "$DEST"
