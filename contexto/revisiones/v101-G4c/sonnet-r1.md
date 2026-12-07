# Sonnet · G4c · ronda 1 (código, commit c3662de)

Revisé de solo lectura el diff completo, `empaquetar.sh` y `.ps1`, `PuestaEnMarcha`, `Traslado`, `RespaldoService` y la nota
G1a de `contexto/05-modulos.md`. No ejecuté nada.

## ¿Puede el lanzamiento publicar sin pruebas ni prueba de arranque?
No encontré un camino.
- `lanzamiento.yml`: el trabajo `pruebas` llama a `pruebas.yml` con `ref` (etiqueta o rama del `workflow_dispatch`); `linux` y
  `windows` tienen `needs: pruebas`; `publicar` tiene `needs: [linux, windows]` con el `if` por omisión (success). Si falla
  cualquiera, los siguientes quedan omitidos. Pasa igual con `workflow_dispatch`.
- La prueba de arranque de Linux ignora el código de salida a propósito (`|| true`), pero el último comando es
  `grep -qx "OK CONFIGURACION_INICIAL" resultado.txt`, que falla si el archivo falta o dice otra cosa. La de Windows lanza
  excepción si no termina en 120 s, si no hay archivo o si el texto no es exactamente ese.
- `pruebas.yml` usa `push: branches-ignore` sin `tags`: una etiqueta no lo dispara por sí sola (no hay corridas dobles).
  `permissions: contents: read` en el llamado no eleva nada. La etiqueta llega a los pasos por variable de entorno (no se
  interpola dentro del script), así que no hay inyección.

## `--comprobar-arranque`
- La guardia usa `System.getProperty("user.home")`, la misma ruta que `CarpetaDatos.predeterminada()`: si ya existe `.okzo`,
  escribe FALLA y sale con 3 antes de `Navegador.iniciar`/`PuestaEnMarcha.iniciar`. No toca datos.
- Salidas: 0 (OK), 2 (otra pantalla), 3 (guardia); `terminarComprobacion` siempre llega a `System.exit`, incluso si no
  puede escribir el archivo. El arranque completo (`PuestaEnMarcha.iniciar`) es síncrono y muestra la pantalla antes de volver,
  así que los 2 s son margen, no una carrera. Si `start()` lanza, JavaFX termina el proceso. Un colgado queda acotado por
  `timeout 120` (Linux) y `WaitForExit(120000)` (Windows).
- `Navegador.mostrada` se asigna en `mostrar`, que es lo que usa `PuestaEnMarcha` para todas sus pantallas.

## Paso de Windows
Bien escrito: `JAVA_TOOL_OPTIONS` solo vive en ese paso y lo hereda el proceso hijo; `Start-Process -PassThru` y
`WaitForExit(int)` devuelven un booleano; en el tiempo agotado se mata el proceso y se lanza error; el resultado se lee con
`-ErrorAction SilentlyContinue` y se compara exacto. La ruta del zip portable (`OKZO\OKZO.exe`) coincide con
`Compress-Archive` de `empaquetar.ps1`; la de Linux (`OKZO/bin/OKZO`) con `tar -C` de `empaquetar.sh`.

## README y volver a la 1.0.0 frente al traslado
- Dónde quedan los datos y el comportamiento del traslado coinciden con G1a (la ruta vieja queda marcada para que la 1.0.0
  falle, y la base nueva va a `.okzo/datos`). Los pasos 1 a 4 son coherentes: renombrar `.okzo`, crear una nueva y copiar
  como `okzo.db` la copia hecha **antes** de migrar (esquema de la 1.0.0).

## Hallazgos
1. [MEDIA] `README.md` («Volver a la versión anterior»): el paso 3 depende de
   `respaldos/okzo-respaldo-…-antes-de-actualizar.db`, pero ese tipo es **automático y rota**:
   `RespaldoService.rotar` conserva solo los 30 automáticos confirmados más recientes, contando juntos cortes y
   «antes-de-actualizar». Con un corte diario, en un mes la copia previa a la 1.0.1 se borra y el procedimiento queda
   imposible sin aviso (las demás copias son de esquema nuevo y la 1.0.0 no las lee). Arreglo mínimo: no rotar (o
   conservar siempre la más antigua) las copias `antes-de-actualizar`; o avisar en el README que solo sirve mientras el
   archivo exista y recomendar guardarlo aparte. Si hay varias, aclarar que se usa la más antigua.
2. [BAJA] `lanzamiento.yml`: la etiqueta del `workflow_dispatch` no se valida. Una entrada como `main` haría `gh release
   create main`, y nada compara la etiqueta con la versión del `pom.xml` (los paquetes toman el nombre de la etiqueta).
   Sugerencia: un primer paso que exija `^v[0-9]+\.[0-9]+\.[0-9]+$` y que `v` + versión del pom sea igual a la etiqueta.
3. [BAJA] `MainApp`: la guardia solo mira `user.home/.okzo`. Con `-Dokzo.db=<ruta real>` más `--comprobar-arranque` (uso
   de desarrollo) la prueba podría abrir y migrar una base de verdad. Sugerencia: negarse también si existe la propiedad
   `okzo.db`.
4. [INFO] Ni `pruebas.yml` ni los trabajos de lanzamiento tienen `timeout-minutes`: una prueba de pantallas colgada
   bloquea el lanzamiento hasta el límite de 6 horas de GitHub.
5. [INFO] `pruebas.yml` no corre en pushes a `main` o `master` (sí en pull requests y, por el lanzamiento, en cada etiqueta).
   Está bien si la rama principal se protege con pull request; si no, un push directo no se prueba.
6. [INFO] En Windows, `-ArgumentList "--comprobar-arranque=$prueba\resultado.txt"` va sin comillas: en `RUNNER_TEMP` no hay
   espacios, pero con una ruta con espacios se partiría.

Veredicto: CAMBIOS REQUERIDOS (solo el hallazgo 1; el resto es opcional)
