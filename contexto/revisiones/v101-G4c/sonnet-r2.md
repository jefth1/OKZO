# Sonnet · G4c · ronda 2 (verificación del commit f25f424)

## Mi hallazgo MEDIA de la r1 (el respaldo «antes-de-actualizar» rotaba)
Corregido. `RespaldoService.rotar` filtra `r.tipo() == Tipo.CORTE` y confirmado en bitácora: los de antes de actualizar, los
manuales y los de antes de restaurar ya no se cuentan ni se borran. La prueba nueva `elRespaldoDeAntesDeActualizarNoRota`
hace 32 cortes después y comprueba que el archivo sigue y que quedan exactamente 30 cortes. El README ahora dice que se
use el más antiguo y que OKZO no borra esos archivos.

## ¿Algo más depende de que esos respaldos roten?
Revisé cada lugar y ninguno depende de la rotación:
- `corteSinRespaldo` y `corteGuardadoSinConstancia` se calculan de la bitácora (`Evento.RESPALDO` y su «incluye hasta el
  registro N»), no de los archivos. `guardadoSinConstanciaHasta` es memoria de la ejecución.
- `ultimo()` lee el último registro de bitácora; una copia que se borrara o no no cambia su resultado.
- La lista de restauración (`disponibles`/`listar`) muestra todos los tipos, con su rótulo; ahora el de antes de actualizar
  permanece en la lista, lo cual es lo deseado. No hay un tope de cantidad que dependa de que roten.
- `confirmadosEn` (nombres con constancia) y la regla de no reutilizar un nombre con constancia no cambian.
- `Tipo.automatico()` ya no lo usa código de producción (solo las pruebas viejas, que cuentan cortes y siguen siendo
  correctas: dos de ellas solo crean cortes).
- Crecimiento en disco: un archivo por actualización de versión; despreciable.

## Los otros cambios
- `MainApp`: la guardia se niega con `-Dokzo.db` o con `.okzo` existente, antes de tocar nada, y sale con 3. El mensaje
  cubre los dos casos.
- `lanzamiento.yml`: el trabajo de Linux compara `v` + `project.version` (de `./mvnw -q help:evaluate -DforceStdout`, que no
  imprime nada más que la versión: el wrapper es silencioso salvo en modo detallado) con la etiqueta, antes de
  empaquetar. `publicar` depende de `linux` (y de `windows`), así que una etiqueta que no coincida no publica. Hay
  `timeout-minutes` en las pruebas (30), Linux (30), Windows (30) y publicar (15). El argumento de Windows va como
  `"…"` con comillas literales: llega al lanzador como un único argumento aunque la ruta tenga espacios.

## Hallazgos
1. [BAJA] `ConfiguracionSeccion` (tarjeta «Respaldos»): sigue diciendo «guarda una copia automática después de cada corte y
   antes de actualizarse, y conserva las 30 más recientes». Ahora son las 30 de corte más recientes y las de antes de
   actualizar no se borran. Ajustar el texto (y, si alguna prueba de pantalla lo compara, la prueba).
2. [INFO] `RespaldoService.Tipo.automatico()` queda sin uso en producción; se puede quitar el campo o dejarlo.

Veredicto: APROBADO
