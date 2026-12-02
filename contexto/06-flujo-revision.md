# 06 · Flujo de trabajo y revisión

## Roles
| Agente | Herramienta | Revisa |
|--------|-------------|--------|
| **Claude Opus 5.5** | Claude Code | Desarrollador principal: escribe el código, corrige y coordina |
| **GPT-6.2 Astra** | Codex (`gpt-6.2-astra`) | **Interfaz (UI):** consistencia visual, temas, legibilidad, layout, capturas |
| **GPT-6.2 Sol** | Codex (`gpt-6.2-sol`) | **Experiencia (UX) y seguridad:** flujos, atajos, errores, autorización, datos |
| **Claude Sonnet** | Subagente de Claude Code | **Código:** errores, lógica, casos borde, pruebas, choque con el resto |

Los revisores **solo leen**: no modifican archivos. Reportan a Opus.

## Ciclo por sección
1. Opus construye la sección, corre `mvn test` (pruebas + capturas) y deja todo compilando.
2. Opus manda la sección a revisión con: archivos de la sección, contexto/, capturas de `target/capturas/`.
   - Codex: `scripts/revisar.sh <astra|sol> <seccion> <ronda> [instrucciones-extra.md]`
   - Sonnet: subagente con `contexto/prompts/sonnet-codigo.md`.
3. Cada revisor responde con el formato de abajo y su reporte se guarda en
   `contexto/revisiones/<seccion>/<revisor>-r<ronda>.md`.
4. Si hay hallazgos, Opus corrige y escribe `contexto/revisiones/<seccion>/respuesta-r<ronda>.md`
   (qué corrigió y, si descarta algo, por qué). La siguiente ronda incluye esa respuesta.
5. Se repite hasta que **los tres aprueban**. Después de 3 rondas completas, las siguientes son
   **de verificación**: cada revisor confirma solo que se corrigió lo pendiente y que no hay errores nuevos.
   Si un desacuerdo con un revisor no se resuelve, se le pregunta al dueño.
6. Sección aprobada → commit.

**Ahorro de uso (decisión del dueño):** los tres revisores trabajan en **nivel medio** (Codex con
`model_reasoning_effort="medium"`, Sonnet con esfuerzo medio) y a Codex solo se le adjuntan las capturas de la
sección (`CAPTURAS='10-*' scripts/revisar.sh …`).

**Mientras un revisor corre pruebas, Opus no corre Maven ni cambia archivos**: comparten `target/` y el árbol de
trabajo, y un `mvn clean` simultáneo produce fallos falsos (`NoClassDefFoundError`). Los cambios esperan a que
lleguen los reportes.

Una sección sin interfaz (solo datos y servicios) la revisan Sonnet y Sol; Astra entra cuando hay pantallas.

## Formato obligatorio del reporte
```
VEREDICTO: APROBADO | CAMBIOS

## Hallazgos
1. [ALTA|MEDIA|BAJA] archivo:línea — problema concreto.
   Por qué importa: …
   Sugerencia: …

## Choques con el resto del proyecto
(o "Ninguno")

## Lo que está bien
(breve)
```
- **ALTA:** error, pérdida de dinero/datos, hueco de seguridad, rompe una decisión del dueño.
- **MEDIA:** comportamiento incorrecto en casos comunes, mala experiencia clara, deuda que estorbará pronto.
- **BAJA:** detalle de pulido.
- `APROBADO` = sin hallazgos ALTA ni MEDIA. Los BAJA se pueden listar con APROBADO.
- Solo reportar lo verificado en los archivos o capturas, con ubicación exacta. Nada de suposiciones.
- No volver a reportar lo que Opus ya descartó con justificación en `respuesta-r*.md`, salvo que la justificación sea incorrecta.
