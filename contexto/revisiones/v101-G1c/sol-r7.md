VEREDICTO: CAMBIOS

## Hallazgos

1. [MEDIA] `RestauracionServiceTest.java:617`, `:620`, `:638` y `:640` — La prueba nueva construye `b ` antes del bloque que contempla rutas inválidas. En Windows, OpenJDK 25 rechaza ese componente con `InvalidPathException` antes de llegar a las comprobaciones. Además, en `b /okzo.db` el espacio queda en medio del valor completo, fuera del alcance del `strip()` que causó el fallo de la ronda 6. [OpenJDK 25, WindowsPathParser.java:164](https://github.com/openjdk/jdk25u/blob/master/src/java.base/windows/classes/sun/nio/fs/WindowsPathParser.java#L164-L191)

   Por qué importa: la prueba falla en Windows y el caso del espacio también habría pasado con la marca anterior en texto plano.

   Sugerencia: prueba el recorte con un nombre de base que termine en un carácter que `strip()` elimine. Separa ese caso del salto de línea y condiciona cada uno a que el sistema admita la ruta.

## Choques con el resto del proyecto

La prueba nueva fallaría al ejecutar en Windows la suite prevista para el lanzamiento. `contexto/05-modulos.md:499`.

## Lo que está bien

- La corrección de producción resuelve el hallazgo de la ronda 6. `fijarPendiente` guarda el destino completo en Base64 y `instalarSiHay` compara la misma codificación. La lectura por líneas y `strip()` ya no alteran los espacios ni los saltos de línea del destino. `core/datos/Restauracion.java:145`, `:153`, `:198`, `:312`, `:316` y `:560`.
- La verificación fue estática. El informe existente de Surefire registra 29 pruebas sin fallos, errores ni omisiones. `target/surefire-reports/com.pos.core.service.RestauracionServiceTest.txt:4`.