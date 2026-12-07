VEREDICTO: APROBADO

Corrió `mvn -q test -Dtest=ArranqueTest`: pasa.

## Hallazgos
Los 4 de la ronda 1, resueltos (aviso sin «borra», `anotarUnaVez` por clave, `marcarSinCopia` revisa bajo el bloqueo,
BLOQUEADA/SIN_ACCESO separados de ILEGIBLE).

5. [BAJA] `Arranque.java:126-131` — Bloqueo o falta de acceso en la base **vieja** impide arrancar aunque la vigente
   esté sana y la vieja ya no se use. Sugerencia: con vigente sana, no bloquear por la vieja.

## Choques con el resto del proyecto
Ninguno. Las tablas de `completa` coinciden con V1 y V3.

## Lo que está bien
`base-nueva`, apartado reanudable, `integrity_check` solo para la copia, versión y vieja completa antes de las reglas.
