#!/usr/bin/env bash
# ============================================================
# Genera okzo-actualizacion.properties: lo que lee OKZO para saber que hay una versión nueva y comprobar que el
# paquete que descargó es el publicado. Se sube al Release junto con los paquetes.
#
# Uso:   empaquetado/manifiesto.sh <version> <carpeta con los paquetes>
#
# Las novedades salen de empaquetado/NOVEDADES.txt: la primera línea es la versión (si no coincide, no se publica: son
# las de la versión anterior) y cada una de las siguientes es un punto, para quien atiende la tienda.
# ============================================================
set -euo pipefail
VERSION="${1#v}"
CARPETA="$2"
NOVEDADES="${NOVEDADES:-$(dirname "$0")/NOVEDADES.txt}"

if [ "$(head -n 1 "$NOVEDADES")" != "$VERSION" ]; then
  echo "NOVEDADES.txt es de la versión $(head -n 1 "$NOVEDADES"), no de la $VERSION: escribe qué trae esta." >&2
  exit 1
fi

{
  echo "version=$VERSION"
  tail -n +2 "$NOVEDADES" | grep -v '^[[:space:]]*$' | awk '{ gsub(/\\/, "\\\\"); print "novedad." NR "=" $0 }'
  for par in "windows-instalador:OKZO-$VERSION-windows-instalador.exe" "windows-portable:OKZO-$VERSION-windows-portable.zip" \
             "linux-deb:okzo_${VERSION}_amd64.deb" "linux-portable:OKZO-$VERSION-linux.tar.gz"; do
    clave="${par%%:*}"
    archivo="${par#*:}"
    if [ -f "$CARPETA/$archivo" ]; then
      echo "$clave=$archivo"
      echo "$clave.sha256=$(sha256sum "$CARPETA/$archivo" | cut -d ' ' -f 1)"
      echo "$clave.tamano=$(wc -c < "$CARPETA/$archivo" | tr -d ' ')"
    elif [ "${EXIGIR_TODOS:-no}" = "si" ]; then
      echo "Falta $archivo en $CARPETA" >&2
      exit 1
    fi
  done
} > "$CARPETA/okzo-actualizacion.properties"
cat "$CARPETA/okzo-actualizacion.properties"
