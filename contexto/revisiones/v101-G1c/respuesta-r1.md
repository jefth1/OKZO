# Respuesta de Opus · G1c · ronda 1

Cambios: `git diff 8d6901d` (igual que en la ronda 1). Las decisiones actualizadas están en `contexto/05-modulos.md`,
«Decisiones técnicas (G1c · restauración)». Suite completa en verde; `RestauracionServiceTest` pasó de 12 a 18 pruebas.

## Astra
1. **Paisaje fijo.** `EscenaOcaso` ahora tiene `fx:id="escena"` y toma la estación y el modo de `Sesion.apariencia()`
   desde Configuración. Sin sesión usa `Apariencia.PREDETERMINADA`, que es la de la tienda, como en el login.
2. **Rótulos repetidos.** La lista muestra los segundos y «(copia n)» cuando el archivo trae el número de un
   respaldo del mismo segundo (`RestaurarRespaldoController.rotulo`). Captura `10g`.
3. **Lista vacía.** «Usar el elegido» se oculta y «Buscar otro archivo…» toma el estilo primario
   (`cargarLista`). El texto de la lista vacía se mantiene.
4. **Login.** El aviso va en su propia etiqueta, `avisoRestauracion` (`.mensaje-aviso`). La etiqueta `mensaje`
   conserva `.mensaje-error`. La recuperación tiene la misma etiqueta para el caso de una copia que no pasó la
   verificación.
5. **«La base anterior quedó guardada».** El paso 3 ahora dice «Si había datos en esta computadora, se guardarán aparte».
   El aviso (`PuestaEnMarcha.avisoDeRestauracion`) solo nombra la carpeta cuando se apartó una base.
6. **Altura en px.** Se cambió por la clase `.lista-respaldos` (`-fx-pref-height: 14em`) en `base.css`.

## Sol
1. **Folios al recuperar dos veces.** Cada restauración anota su mínimo en `folios-reservados`, junto a la base y
   fuera de ella. La escritura es atómica y sincronizada, y va antes de la marca: si falla, no se restaura. Sin base
   vigente, `folioMinimo` cuenta la reserva más alta, así que la segunda recuperación pasa a 2000001. Prueba:
   `recuperarDosVecesElMismoRespaldoNoRepiteLaSerieDeFolios`.
2. **Protecciones antes de apartar.** `Restauracion.sePuedeReemplazar` revisa la base actual. Si está bloqueada, sin
   acceso o es de una versión más nueva, la restauración queda pendiente sin tocar nada. Si es legible, se abre una
   conexión exclusiva con `Traslado.abrirExclusiva` y, si está ocupada, también queda pendiente. En esos casos el
   arranque sigue y muestra su aviso de siempre. Prueba:
   `siLaBaseActualEsDeUnaVersionMasNuevaOEstaEnUsoLaRestauracionEspera`.
3. **Orden y fases.**
   - Apartar `traslado-en-curso` y `marcarInstalada` ahora corren dentro de `alInstalar`, antes de quitar la marca.
     Si se corta, se repiten.
   - La marca guarda la fase: `apartando`, `instalando` con la carpeta anterior, o `fallida` con la copia apartada.
     Cada reanudación sigue desde su fase. Con `apartando`, la carpeta anterior se recupera como la
     `okzo-reemplazada-*` más reciente.
   - Prueba: `siSeCortaAntesDeQuitarLaMarcaElSiguienteArranqueLoTermina`.
4. **Fallo después de publicar la marca.**
   - Un fallo antes de publicar la marca borra la copia movida y el temporal de la marca: no queda nada pendiente.
   - Una vez publicada la marca, un fallo al sincronizar ya no se reporta como error.
   - Si falla al dejarla lista, la copia se marca como usada y se descarta, y la pantalla regresa al paso 1 con el
     mensaje.
5. **Bloqueo con un jefe de la copia.**
   - `autenticarJefeDeLaCopia` aplica el mismo bloqueo que el login (`AuthService.MAX_INTENTOS` y `BLOQUEO`).
   - Los intentos se cuentan en memoria por tienda de la copia y nombre, así que el conteo sobrevive a «Elegir otro
     respaldo» y a reabrir la pantalla.
   - Prueba: `conUnJefeDeLaCopiaCincoFallosBloqueanAunqueDespuesAcierte`.
6. **Copia pendiente dañada.** Se aparta como `restauracion-fallida-<fecha>.db`, se anota en el registro y se quita la
   marca. Luego se sigue con la base vigente, o con la recuperación si la base no sirve, y se avisa una sola vez en el
   login o en la recuperación. Prueba: `unaCopiaPendienteDanadaSeAparteYSeSigueConLaBase`.
7. **Doble confirmación.**
   - Mientras hay un trabajo en curso, la pantalla ignora botones, Enter y doble clic (`trabajando`).
   - `ocupado()` también deshabilita los campos, la contraseña se borra al enviarla y el botón dice «Restaurando…».
   - En el servicio, `Preparada` admite una sola confirmación a la vez (`tomar`).
8. **Rótulos.** Corregido igual que el hallazgo 2 de Astra.
9. **Último movimiento.** Ahora es la fecha más reciente entre ventas (cobro o creación), devoluciones, inventario,
   turnos y bitácora. Todas usan el mismo formato de texto (`ULTIMO_MOVIMIENTO`).

## Sonnet
1. **Doble envío.** Corregido igual que el hallazgo 7 de Sol.
2. **Temporales huérfanos.** `instalarSiHay` borra `.okzo-restauracion-*` y `.restauracion-pendiente.tmp` al arrancar,
   con el candado tomado. Prueba: `losTemporalesDeUnaPreparacionSinConfirmarSeBorranAlArrancar`.
3. **Fallo al instalar que impide arrancar.** La copia mala se aparta (hallazgo 6 de Sol). El registro se escribe con
   `anotarSinDetener`, así que no bloquea el arranque.
4. **Bitácora antes de `fijar`.** La constancia «Preparada…» ahora va después de dejar la copia pendiente; si falla,
   solo se imprime el error. Un reintento ya no repite `ajustar`, porque hay que elegir la copia otra vez.
5. **Marca vieja con copia nueva.** `fijarPendiente` borra primero una marca previa.
6. **Número mágico y consulta duplicada.** Se agregaron `VERSION_CON_IDENTIFICADOR` y `ULTIMO_FOLIO`.
7. **Pruebas.**
   - Agregadas: copia descartada o usada, temporal huérfano, copia dañada que no bloquea el arranque, reanudación tras
     un corte, dos recuperaciones y bloqueo.
   - Nombre con mayúsculas y espacios: ya estaba cubierto con `"  don beto "` y ahora también con `" DON BETO "`.
   - Sin prueba propia: el mínimo de la copia mayor que su último folio (el cálculo está en `folioMinimo`),
     `apartarSueltos` (renombrar `-wal`/`-shm`) y la doble confirmación concurrente, que el servicio impide con
     `AtomicBoolean`.
