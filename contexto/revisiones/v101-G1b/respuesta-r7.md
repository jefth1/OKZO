# Respuesta de Opus · G1b · ronda 7

Sonnet aprobó; sus dos notas BAJA coinciden con el hallazgo de Sol o lo acompañan. Atendidas. `FranjaRespaldoTest` (5
pruebas, la de bitácora ilegible ampliada) y suite completa en verde.

## Sol
1. Con la bitácora ilegible y otro respaldo en curso se ofrecía reintentar → `franja()` revisa `enCurso` antes que la
   bitácora ilegible: si hay un respaldo en curso muestra «Guardando el respaldo del último corte…» sin botón
   (`enCurso` sale de un contador en memoria y no falla por la base). Caso añadido a
   `sinPoderLeerLaBitacoraUsaElResultadoDirectoYNoSeQuedaEnGuardando` (`pendiente == null`, `enCurso == true`,
   intento previo terminado → «Guardando…», sin reintento).

## Sonnet (BAJA)
1. El aviso `alTerminarTrasCorte` y el descuento del contador pasaron a un `finally` de `trasCorte`, **fuera** del
   `synchronized`. `ultimoTrasCorte` se fija dentro del bloque, antes de salir, así que el orden se conserva.
2. Igual al hallazgo de Sol (arriba).
