# Revisión de código · 1.0.1 · G1c · ronda 3 (Claude Sonnet)

Leí `Restauracion.java` completo (nuevo núcleo), `Traslado.abrirExclusiva`, `Arranque.preparar/instalarRestauracion/paraAplazo`,
`PuestaEnMarcha.instalarRestauracionJuntoA`, `InspectorBase` (solo lectura) y la lista de las 22 pruebas. No corrí nada.

## Lo pedido

**Conexión exclusiva y reemplazo en Linux.** `abrirExclusiva` deja el diario en DELETE (sin WAL), `locking_mode=EXCLUSIVE` y
termina con `COMMIT`; la escritura de `user_version` ya borró su `-journal` al confirmar. Después solo hay `BEGIN EXCLUSIVE` sin
escrituras, así que el pager no abre diario: al cerrar solo hace rollback de una transacción vacía y no intenta borrar ni crear
`-journal`. Renombrar encima del archivo abierto es válido en POSIX (la conexión conserva el inodo viejo, los bloqueos fcntl son
por inodo y se sueltan al cerrar); el nuevo archivo es otro inodo sin diario. Las pruebas de instalación corren este camino en
Linux. Conclusión: correcto y no queda `-journal` de la base vieja junto a la nueva (ver hallazgo 1 para el caso dañada/ausente).

**Fases de la marca al reanudar.** Recorrí los cortes: durante la copia (`apartando`: base intacta, se reusa la carpeta anotada y
`REPLACE_EXISTING`), tras `instalando` y antes de reemplazar (se repite todo sobre la misma carpeta; la base no cambió), tras
reemplazar y antes de quitar la marca (sin copia, `huella(base)` coincide → instalada, se repite `alInstalar`, que es
idempotente), y `fallida` (nombre validado con `nombreSimple`). La huella la calcula `fijarPendiente` con la copia ya en un solo
archivo, `copiaValida`/`InspectorBase` abren en solo lectura (no alteran los bytes), así que la huella sigue valiendo después de
reemplazar. Correcto.

**El aplazamiento nunca deja abrir la base.** `Arranque.preparar` devuelve `paraAplazo(...)` antes de `decidir()` y
`PuestaEnMarcha` hace lo mismo con `-Dokzo.db`; no hay otra ruta que abra la base tras ese retorno. Correcto.

## Hallazgos

1. (media) `Restauracion.java:462-475` (`apartarSueltos`) y `:334` (`guardarAparte`): solo se tratan `-wal` y `-shm`; un
   `<base>-journal` suelto no. Escenario: apagón en medio de una escritura deja la base con un diario "caliente"; `inspeccionar`
   (solo lectura) no puede revertirlo y la clasifica como dañada (o la base falta y queda el `-journal`). La rama de base dañada
   no toma la base en exclusiva (no hay quien haga el rollback) y `reemplazar` mueve la restaurada junto a ese `-journal`: en el
   primer arranque SQLite lo ve como diario caliente y aplica páginas de otra base sobre la restaurada (corrupción). Además esa
   copia "tal cual" de la anterior pierde su diario. Corrección: incluir `"-journal"` en `apartarSueltos` y en la lista de
   `guardarAparte(conDiario=true)`; prueba análoga a `sinBaseUnDiarioSueltoSeApartaParaQueNoSeLePegueALaCopia` con `-journal`.

2. (baja) `Restauracion.java:253-266`: el `close()` del try-with-resources está dentro del mismo `try` que `catch (SQLException)`.
   En Linux el reemplazo ya ocurrió dentro del bloque; si el `close()` lanzara (p. ej. un error al soltar la base renombrada), se
   devuelve `OCUPADA` aunque ya está instalada: el arranque muestra «otra ventana usando los datos» y no abre; el siguiente
   arranque lo corrige por la huella, pero el mensaje es falso. Corrección: guardar un `boolean reemplazada` y, si es true,
   ignorar (imprimir) la excepción de cierre y continuar a `alInstalar`.

3. (baja) `Restauracion.java:263-266`: cualquier `SQLException` al tomar una base legible (error de E/S, disco) se reporta como
   `OCUPADA`, con texto de «otra ventana». Es seguro (no toca nada) pero el aviso engaña y no hay salida. Aceptable si el
   texto del aviso en ese caso sugiere pedir ayuda; considerar un estado propio o mencionar el detalle en el registro
   `restauraciones.log`.

4. (baja, pruebas) Sin prueba: reanudar con `fase=apartando`/`instalando` y la base presente (re-copia a la misma carpeta),
   `-journal` suelto (hallazgo 1), y el corte tras reemplazar en el camino Windows. Lo verifiqué por lectura.

Veredicto: CAMBIOS REQUERIDOS
