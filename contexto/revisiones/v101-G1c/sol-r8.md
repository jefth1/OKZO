VEREDICTO: APROBADO

## Hallazgos

1. [BAJA] `RestauracionServiceTest.java:634` — El auxiliar convierte cualquier `IOException` al crear la carpeta privada en una omisión por nombre no admitido.
   Por qué importa: un fallo de permisos o de E/S puede dejar el caso sin ejecutar y quedar registrado como una limitación del nombre.
   Sugerencia: conserva la omisión por `InvalidPathException` y deja que se propaguen los errores de E/S inesperados.

## Choques con el resto del proyecto

Ninguno.

## Lo que está bien

- Las dos pruebas corrigen el hallazgo de la ronda 7. El espacio queda al final de la ruta completa y el salto de línea va justo después del nombre de la base vecina. Si el sistema rechaza alguno de esos nombres al resolverlo, se omite solo ese caso. `RestauracionServiceTest.java:615`, `:620`, `:632`.
- Ambas pruebas comprueban que la instalación en la vecina termina en `FALLIDA`, que su tabla `tienda` sigue vacía y que la restauración sí se instala en su destino original. `RestauracionServiceTest.java:651`.
- La revisión fue estática. El informe existente de Surefire registra 30 pruebas en Linux, con cero fallos, errores u omisiones. `target/surefire-reports/com.pos.core.service.RestauracionServiceTest.txt:4`.