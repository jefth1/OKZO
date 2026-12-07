#!/usr/bin/env bash
# =============================================================
# Manda una sección a revisión con un agente de Codex (solo lectura).
#
#   scripts/revisar.sh <astra|sol> <seccion> <ronda> [instrucciones-extra.md]
#
#   Variables opcionales (para ahorrar uso):
#     ESFUERZO=medium      esfuerzo de razonamiento de Codex (low | medium | high); por omisión, medium
#     CAPTURAS='10-*'      qué capturas de target/capturas adjuntar (patrones separados por espacio,
#                          p. ej. '9h* 11-* 12*'); por omisión, todas
#
#   astra → GPT-6.2 Astra: interfaz (UI)
#   sol   → GPT-6.2 Sol:   experiencia de uso (UX) y seguridad
#
# El reporte queda en contexto/revisiones/<seccion>/<revisor>-r<ronda>.md
# Las capturas de target/capturas/*.png se adjuntan como imágenes.
# =============================================================
set -euo pipefail

revisor="${1:?Falta el revisor: astra | sol}"
seccion="${2:?Falta la sección (p. ej. modulo1)}"
ronda="${3:?Falta el número de ronda}"
extra="${4:-}"

raiz="$(cd "$(dirname "$0")/.." && pwd)"

case "$revisor" in
  astra) modelo="gpt-6.2-astra"; prompt="$raiz/contexto/prompts/astra-ui.md" ;;
  sol)   modelo="gpt-6.2-sol";   prompt="$raiz/contexto/prompts/sol-ux-seguridad.md" ;;
  *) echo "Revisor desconocido: $revisor (usa astra o sol)" >&2; exit 1 ;;
esac

destino="$raiz/contexto/revisiones/$seccion"
mkdir -p "$destino"
reporte="$destino/$revisor-r$ronda.md"

# Instrucciones = prompt fijo del revisor + datos de esta sección y ronda
instrucciones="$(cat "$prompt")

## Esta revisión
- Sección: **$seccion** · Ronda: **$ronda**
- Respuestas previas de Opus (si existen): contexto/revisiones/$seccion/respuesta-r*.md"
if [[ -n "$extra" ]]; then
  instrucciones="$instrucciones

$(cat "$extra")"
fi

# Capturas como imágenes adjuntas (solo si existen)
imagenes=()
shopt -s nullglob
read -ra patrones <<<"${CAPTURAS:-*}"
for patron in "${patrones[@]}"; do
  for img in "$raiz"/target/capturas/$patron.png; do
    imagenes+=(-i "$img")
  done
done

printf '%s\n' "$instrucciones" | codex exec \
  -m "$modelo" \
  -c model_reasoning_effort="\"${ESFUERZO:-medium}\"" \
  -s read-only \
  -c approval_policy='"never"' \
  --ephemeral \
  --color never \
  -C "$raiz" \
  -o "$reporte" \
  - "${imagenes[@]}" > "$destino/$revisor-r$ronda.log" 2>&1
# Nota: el "-" (leer instrucciones de stdin) va antes de las imágenes porque -i acepta varios archivos

echo "Reporte: $reporte"
head -1 "$reporte"
