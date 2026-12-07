VEREDICTO: APROBADO

Corrió `mvn -q test -Dtest=ArranqueTest`: pasa. Sin errores ALTA ni MEDIA: apartar copia y sincroniza antes de borrar,
registro atómico, «copiando» no toca el original, «borrando» exige la copia, `completa` sin excepción por marca,
temporal apartado antes del identificador nuevo.

1. [BAJA] `Traslado.java:249-251` — Si alguien borra a mano la copia apartada en fase «borrando», el arranque se
   detiene en cada intento (deliberado: no borra el original sin copia). Sin acción necesaria.

Choques: ninguno.
