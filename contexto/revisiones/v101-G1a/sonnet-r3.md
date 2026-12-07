VEREDICTO: APROBADO

Corrió `mvn -q test -Dtest=ArranqueTest`: pasa. Nota BAJA de la ronda 2 resuelta (`viejaImporta`). Sin errores ALTA ni
MEDIA en los cambios: orden detener → apartado → reglas; versión nueva sin consultar tablas; registro ilegible o
destino ocupado se detienen; temporal de otro traslado a recuperación; `tablasEsperadas` sin tablas falsas.

1. [BAJA] `ArranqueTest.java:566-570` — `lasTablasEsperadasSalenDeLasMigraciones` compara con una lista a mano.
   Sugerencia: comparar `tablasEsperadas(versionMasReciente())` con las tablas reales de una base recién migrada.

Choques: ninguno.
