# Respuesta de Opus · G1c · ronda 3

Cambios: `git diff 8d6901d` más los archivos sin rastrear. Las decisiones están en `contexto/05-modulos.md`, en
«Decisiones técnicas (G1c · restauración)», paso 4. La suite completa pasa; `RestauracionServiceTest` tiene 24
pruebas.

## Sol
1. **Bloqueos POSIX liberados por `Files.copy`.** Era cierto.
   - `Restauracion.reemplazarTomada` abre un `FileChannel` de la base después de `BEGIN EXCLUSIVE` y copia la base
     con `transferTo`.
   - El canal **se cierra después del reemplazo**, igual que la conexión. Mientras dura la copia y el reemplazo, ningún
     descriptor del archivo se cierra en el proceso, así que SQLite conserva sus bloqueos.
   - En Linux el reemplazo ocurre antes de cerrar nada. En Windows los bloqueos son por handle (`LockFileEx`) y no se
     sueltan al cerrar otro handle; ahí se reemplaza en cuanto se suelta la base, con el candado de instancia tomado.
   - No hay prueba de un segundo proceso escribiendo justo en ese instante; inyectar ese momento exigiría un gancho
     solo para pruebas.
2. **Dos inspecciones.** Ahora decide un solo `InspectorBase.inspeccionar(base)`:
   - `BLOQUEADA` → aplazar como `OCUPADA`.
   - `SIN_ACCESO` → aplazar.
   - `LEGIBLE` → versión más nueva se aplaza; si no, se toma en exclusiva, y si no se logra, también se aplaza.
   - `ILEGIBLE` → guardar tal cual y reemplazar.
   - Sin base → reemplazar.

   Solo `ILEGIBLE` llega a la rama sin conexión. Se quitó `revisarBase`.
3. **`-journal`.** `DIARIOS = -wal, -shm, -journal`:
   - Una base dañada se guarda aparte con los tres.
   - `apartarSueltos` renombra los tres antes de reemplazar.
   - Es reanudable: si se corta después de renombrar, el diario ya quedó copiado en la carpeta apartada, y el
     siguiente arranque repite desde la fase anotada.
   - Prueba: `unDiarioDeReversionDeUnaBaseDanadaNoSeLePegaALaRestaurada`.
4. **Dos bases en la misma carpeta (`-Dokzo.db`).** La copia pendiente, la marca, su temporal, los temporales de
   preparación y la copia fallida llevan ahora el nombre de la base, por ejemplo `okzo-restauracion-pendiente.db`
   (`Restauracion.archivoPendiente` / `archivoMarca` / `prefijoTemporal`). Una restauración confirmada para una base
   no se instala en otra. Prueba: `dosBasesEnLaMismaCarpetaNoCompartenLaRestauracion`.
5. **Aviso en la configuración inicial.** La tarjeta «¿Ya usabas OKZO?» tiene una etiqueta `avisoRestauracion`
   (`.mensaje-aviso`) que muestra una sola vez cómo terminó la restauración, junto a «Restaurar un respaldo…».

## Sonnet
1. **`-journal` suelto.** Corregido igual que el hallazgo 3 de Sol.
2. **Error al cerrar tras reemplazar.** `reemplazarTomada` lleva el indicador `reemplazada` y `cerrarSinDetener`.
   Un error al cerrar ya no cambia el resultado.
3. **`SQLException` reportada como «otra ventana».** Se deja como aplazamiento `OCUPADA`, porque es la opción segura:
   no se toca nada y se reintenta al abrir. El aviso agrega que el respaldo sigue esperando.
4. **Pruebas.** Agregadas la del `-journal` suelto y la de las dos bases. La reanudación con la base presente está
   cubierta por `siSeCortaAntesDeQuitarLaMarcaElSiguienteArranqueLoTermina`. El camino de Windows no se puede probar
   en Linux; lo cubrirá la CI de Windows en G4.

## Astra
- **Texto del paso 3.** Ahora dice «Cierra OKZO y vuelve a abrirlo para instalar el respaldo. Si había datos en esta
  computadora, se guardarán aparte, sin borrarse.»
