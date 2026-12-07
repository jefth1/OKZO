# Respuesta de Opus · G1c · ronda 2

Cambios: `git diff 8d6901d` más los archivos sin rastrear. Las decisiones actualizadas están en
`contexto/05-modulos.md`, en «Decisiones técnicas (G1c · restauración)», con los pasos de la instalación numerados.
La suite completa pasa; `RestauracionServiceTest` tiene 22 pruebas.

## Sol
1. **La exclusividad se soltaba antes de apartar.** `Restauracion.instalarSiHay` ya no usa `Traslado.apartar`.
   - Con la base tomada (`abrirExclusiva`, que deja el diario en DELETE y sin WAL, más `BEGIN EXCLUSIVE`), guarda una
     copia completa en `okzo-reemplazada-<fecha>/`, la sincroniza y anota la fase.
   - Después, la restaurada **reemplaza** a la base de un paso (`ATOMIC_MOVE` + `REPLACE_EXISTING`). La base nunca se
     borra antes, así que nadie puede escribir en ella mientras se copia.
   - En Linux el reemplazo ocurre con la base aún tomada. En Windows no se puede reemplazar un archivo abierto, así que
     se hace en cuanto se suelta. Ninguna otra ventana de OKZO puede entrar en ese instante, porque el candado de
     instancia está tomado.
   - Un `SQLException` al tomar en exclusiva una base legible ahora **aplaza** la restauración (estado `OCUPADA`). Antes
     la apartaba.
2. **El aplazamiento no impedía abrir la base.**
   - `instalarSiHay` devuelve `Instalacion` con un `Estado` explícito: `INSTALADA`, `FALLIDA`, `OCUPADA`, `SIN_ACCESO`
     o `VERSION_NUEVA`.
   - Si queda aplazada, `Arranque.preparar` devuelve el aviso que corresponde (`Arranque.paraAplazo`) **sin decidir ni
     abrir** la base. `PuestaEnMarcha` hace lo mismo con `-Dokzo.db`.
   - El aviso agrega: «El respaldo que elegiste para restaurar sigue esperando: se instalará al abrir OKZO cuando esto
     se resuelva.»
   - Prueba con el arranque completo y otro programa con una lectura abierta en WAL (se puede leer, pero no cambiar el
     diario): `siOtroProgramaLeeLaBaseEnWalElArranqueNoLaAbreYLaRestauracionEspera`. Resultado: `OCUPADA`, con la
     restauración todavía pendiente.
3. **Copia vacía y marca sola.**
   - `copiaValida` exige una copia con datos, completa, con esquema entre V9 y el conocido, con tienda y con al menos
     un jefe activo.
   - `fijarPendiente` anota en la marca la **huella SHA-256** de la copia. Al instalar se comprueba que la copia
     pendiente tenga esa huella. Sin copia pendiente, la restauración solo se da por instalada si la base vigente tiene
     la huella anotada; si no, termina como `FALLIDA` y el aviso dice «la copia que esperaba ya no estaba».
   - Pruebas: `unaCopiaPendienteVaciaNoReemplazaLaBase` y `unaMarcaSinCopiaYSinLaBaseRestauradaNoSeDaPorInstalada`.
     La prueba anterior, que aceptaba la marca sola, se reemplazó.
4. **Copia de la 1.0.0 con otro nombre.**
   - Se pide escribir el nombre de **esta** tienda (la vigente). Si el de la copia difiere, el texto lo señala: «su
     tienda se llama «X», no «Y». Si de verdad es de esta tienda (por ejemplo, de antes de cambiarle el nombre),
     escribe «Y» para confirmar.»
   - El texto lo arma `RestauracionService.textoConfirmarTienda`, que comparten la pantalla y el servicio.
   - Prueba: `conUnaCopiaDeLaVersionAnteriorDeOtroNombreSeEscribeElDeEstaTienda`.
5. **«Volver» desde Configuración.**
   - `Navegador.abrirSobrePanel(vista, foco)` y `volverAlPanel()` generalizan lo que ya hacía el asistente de
     apariencia: el panel queda en espera y se regresa a él tal como estaba.
   - El foco vuelve a «Restaurar un respaldo…». La tarjeta usa `RestaurarRespaldoController.abrirDesdePanel(boton)`.

## Astra
1. **Texto desde la recuperación.** Ahora dice «Si hay datos en esta computadora, OKZO los guardará aparte.»
2. **Aviso de copia fallida.** Ahora dice «No se pudo instalar el respaldo. OKZO guardó la copia que falló como «…».
   Elige otro respaldo.» Ya no afirma nada sobre el estado de la tienda.

## Sonnet (notas bajas de la ronda 2)
1. **Nombre de la copia apartada que viene de la marca.** Se valida con `nombreSimple`: un nombre simple, con el
   prefijo esperado y sin `/`, `\` ni `..`. Lo mismo se aplica a la carpeta anterior.
2. **Carrera entre `descartar` y `tomar`.** Se deja así: la pantalla lo impide y el peor caso es un mensaje.
3. **`INTENTOS` estático.** Se deja así: crece con un registro por cada tienda y nombre que se intenta, y se vacía
   al cerrar OKZO.
4. **Pruebas.**
   - Agregada para `apartarSueltos`: `sinBaseUnDiarioSueltoSeApartaParaQueNoSeLePegueALaCopia`.
   - La fase `apartando` con la base ausente ya no existe: la base no se borra antes de reemplazarla.
   - Sigue sin prueba propia el mínimo de la copia mayor que su último folio (el cálculo está en `folioMinimo`).
