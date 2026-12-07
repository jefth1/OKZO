# Alcance · 1.0.1 · G4c: lanzamiento

Revisa los commits `c3662de`, `f25f424` (notas de Sonnet r1) y `f020928` (texto de Respaldos), con `git show <hash>`. El detalle está en `contexto/05-modulos.md`, en la nota «Hecho
(G4c)» de la sección G4.

## Qué entra
- `.github/workflows/pruebas.yml` (nuevo) y `.github/workflows/lanzamiento.yml`.
- `MainApp` (`--comprobar-arranque`) y `Navegador.mostrada()`.
- `pom.xml` (1.0.1) y los comentarios de `empaquetado/empaquetar.sh` y `.ps1`.
- `README.md`, `empaquetado/NOTAS.md` y `CLAUDE.md`.

## Preguntas para los revisores
- ¿Hay algún camino por el que el lanzamiento publique sin que pasen las pruebas o la prueba de arranque?
- ¿`--comprobar-arranque` puede tocar datos de una tienda o quedarse colgado?
- ¿El paso de Windows (`Start-Process`, `JAVA_TOOL_OPTIONS`, `WaitForExit`) está bien escrito?
- ¿Las instrucciones para volver a la 1.0.0 funcionan con lo que hace el traslado (`contexto/05-modulos.md`, G1a)?
