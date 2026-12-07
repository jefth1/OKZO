VEREDICTO: CAMBIOS

Corrió `mvn -q test -Dtest=ArranqueTest`: pasa.

## Hallazgos
1. [MEDIA] `InicioSeccion.java:63-64` — El aviso manda a «cerrar y borrar esa copia anterior»; esa base tiene datos reales que OKZO no fusionó. Borrarla los pierde. Sugerencia: no mandar a borrar; guardarla y pedir ayuda.
2. [BAJA] `Arranque.java:204-205` — La línea anotada incluye la fecha de modificación y `anotarUnaVez` compara la línea completa: con la copia vieja en uso se agrega una línea por arranque. Sugerencia: comparar sin la fecha.
3. [BAJA] `Arranque.java:176-179`, `Traslado.java:106-110` — Una vieja de 0 bytes cuenta como legible, sin marca ni jefe; `marcarSinCopia` agrega `traslado` pero no `version_esquema` en 8. Sugerencia: crearla en la misma transacción.
4. [BAJA] `InspectorBase.java:292` — Toda `SQLException` es ILEGIBLE, incluido busy tras 2 s: una vieja en escritura saldría como «dañada». Sugerencia: distinguir ocupada.

## Choques con el resto del proyecto
Ninguno.

## Lo que está bien
Bloqueo exclusivo, orden de pasos y sincronización, publicación sin reemplazar y verificación de la copia, InspectorBase solo lee, nunca se borra nada, candado libera en errores, 23 pruebas cubren cada regla.
