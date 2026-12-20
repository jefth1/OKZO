#!/usr/bin/env bash
# ============================================================
# Prueba de punta a punta de la actualización en Linux, con los paquetes de verdad: abre el OKZO recién empaquetado, le
# ofrece una versión 99.0.0 (el mismo programa con otro número) desde esta misma computadora, y comprueba que se
# descargó, se instaló y se volvió a abrir solo. Si esto falla, las tiendas no podrían recibir la siguiente versión.
#
# Uso:   empaquetado/probar-actualizacion.sh portable|deb      (después de empaquetar.sh)
# Necesita python3 y una pantalla (xvfb-run sirve). «deb» instala y quita paquetes: solo en una computadora de pruebas.
# ============================================================
set -euo pipefail
cd "$(dirname "$0")/.."
TIPO="$1"
NUEVA=99.0.0
FALSA=target/prueba-actualizacion
PRUEBA="$(mktemp -d)"
mkdir -p "$PRUEBA/casa" "$PRUEBA/app con espacios"
SERVIDOR=""
terminar() {
  if [ -n "$SERVIDOR" ]; then kill "$SERVIDOR" 2>/dev/null || true; fi
  pkill -f "$PRUEBA/app con espacios/OKZO/bin/OKZO" 2>/dev/null || true
  if [ "$TIPO" = deb ]; then pkill -f /opt/okzo/bin/OKZO 2>/dev/null || true; fi
}
trap terminar EXIT

if [ ! -f "$FALSA/okzo-actualizacion.properties" ]; then
  SIN_COMPILAR=si DEST="$FALSA" bash empaquetado/empaquetar.sh "$NUEVA"
  printf '%s\nVersión de prueba: no se publica\n' "$NUEVA" > "$FALSA/novedades.txt"
  NOVEDADES="$FALSA/novedades.txt" bash empaquetado/manifiesto.sh "$NUEVA" "$FALSA"
fi
# Las mismas direcciones que usa GitHub
mkdir -p "$PRUEBA/web/latest/download" "$PRUEBA/web/download"
cp "$FALSA/okzo-actualizacion.properties" "$PRUEBA/web/latest/download/"
ln -s "$PWD/$FALSA" "$PRUEBA/web/download/v$NUEVA"
PUERTO="$(python3 -I -c 'import socket; s = socket.socket(); s.bind(("127.0.0.1", 0)); print(s.getsockname()[1])')"
python3 -I -m http.server "$PUERTO" --bind 127.0.0.1 --directory "$PRUEBA/web" >"$PRUEBA/web.log" 2>&1 &
SERVIDOR=$!
sleep 1

if [ "$TIPO" = deb ]; then
  sudo apt-get install -y ./target/paquete/okzo_*_amd64.deb >/dev/null
  PROGRAMA=/opt/okzo/bin/OKZO
else
  tar -xzf target/paquete/OKZO-*-linux.tar.gz -C "$PRUEBA/app con espacios"
  PROGRAMA="$PRUEBA/app con espacios/OKZO/bin/OKZO"
fi

export JAVA_TOOL_OPTIONS="-Duser.home=$PRUEBA/casa -Dokzo.actualizaciones=http://127.0.0.1:$PUERTO/"
codigo=0
timeout -k 10 120 "$PROGRAMA" --comprobar-actualizacion="$PRUEBA/resultado.txt" || codigo=$?
cat "$PRUEBA/resultado.txt"
test "$codigo" -eq 0
grep -qx "OK $NUEVA" "$PRUEBA/resultado.txt"

# El ayudante instala y vuelve a abrir OKZO: al abrirse, la versión nueva lo anota
REGISTRO="$PRUEBA/casa/.okzo/actualizaciones/actualizaciones.log"
for _ in $(seq 60); do
  if grep -q "Actualizada de la .* a la $NUEVA" "$REGISTRO"; then
    cat "$REGISTRO"
    ls "$PRUEBA/app con espacios"
    test -z "$(find "$PRUEBA/app con espacios" -maxdepth 1 -name 'okzo-actualizacion-*')" # no deja restos
    echo "OK: se actualizó ($TIPO) a la $NUEVA y se volvió a abrir"
    exit 0
  fi
  sleep 1
done
echo "FALLA: no se actualizó en un minuto" >&2
cat "$REGISTRO" >&2
exit 1
