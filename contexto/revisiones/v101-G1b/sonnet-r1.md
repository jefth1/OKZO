VEREDICTO: APROBADO

Corrió `mvn -q test -Dtest='RespaldoServiceTest'`: pasa. Capas, autorización (jefe en el servicio; tras el corte sin
jefe, como se decidió) y SQL parametrizado correctos.

1. [BAJA] `RespaldoService.java:299, 358-367` — Un fallo después de publicar (borrar el temporal, sincronizar la
   carpeta) se reporta como fallo total aunque el respaldo quedó. Sugerencia: borrado no fatal; separar «no
   sincronizado».
2. [BAJA] Temporales huérfanos `.okzo-respaldo-*.tmp` nunca se limpian. Sugerencia: borrarlos al rotar si tienen más de
   un día.
3. [BAJA] Faltan pruebas de rutas de error (temporal borrado al fallar, publicar sin enlaces, `antesDeActualizar`
   fallido, confirmar destino no privado).
4. [BAJA] La rotación depende de la fecha del nombre (reloj que retrocede). Sugerencia: documentarlo.

Choques: ninguno.
