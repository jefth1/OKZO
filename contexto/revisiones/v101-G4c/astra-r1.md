VEREDICTO: CAMBIOS

## Hallazgos

1. [MEDIA] `README.md:35`, `empaquetado/NOTAS.md:21` y `empaquetado/NOTAS.md:44` — Los tres pasajes indican «Respaldar ahora» para guardar en una USB. Ese botón guarda la copia en la computadora. El botón que abre el selector es «Respaldar en otra carpeta…» (`ConfiguracionSeccion.java:134` y `ConfiguracionSeccion.java:268`).
   Por qué importa: El jefe puede seguir la guía, ver la confirmación de éxito y retirar la USB sin llevarse el respaldo. La captura `10f-jefe-respaldos.png` muestra ambos botones y confirma que la copia quedó en la carpeta de OKZO.
   Sugerencia: Usar en los tres pasajes la instrucción «En Configuración → Respaldos, pulsa “Respaldar en otra carpeta…” y elige la memoria USB».

2. [MEDIA] `.github/workflows/lanzamiento.yml:120` — El paso de publicación reúne todos los artefactos en `paquetes`, incluido `capturas`, generado en `.github/workflows/pruebas.yml:42`. Después entrega `paquetes/*` al comando que publica la versión.
   Por qué importa: Las capturas de revisión pueden aparecer entre las descargas que la tienda usa para instalar OKZO.
   Sugerencia: Filtrar la descarga de artefactos con `pattern: okzo-*` para incluir solo `okzo-linux` y `okzo-windows`.

3. [ALTA] `MainApp.java:39` y `MainApp.java:73` — Incluso cuando detecta una tienda existente y cancela el arranque, la comprobación escribe el mensaje de fallo en la ruta recibida como argumento. La escritura reemplaza el contenido si el archivo ya existe.
   Por qué importa: Un error al elegir el archivo de resultado puede sobrescribir una base o un respaldo. La comprobación alcanza esa escritura incluso cuando se activa la protección de `.okzo`.
   Sugerencia: Crear el archivo de resultado con `CREATE_NEW` y terminar con código de error si la ruta ya existe o falla la escritura.

4. [MEDIA] `.github/workflows/lanzamiento.yml:58` y `.github/workflows/lanzamiento.yml:103` — Linux descarta el código de salida de `timeout` y Windows comprueba que el proceso terminó, pero omite su código de salida. Ambos aceptan el texto de éxito que la aplicación escribe antes de terminar.
   Por qué importa: Si el proceso falla después de escribir «OK CONFIGURACION_INICIAL», el lanzamiento puede continuar. En Linux también puede continuar si se agota el plazo después de esa escritura.
   Sugerencia: Exigir ambas señales en los dos sistemas: código de salida cero y archivo de resultado correcto. En Linux, quitar `|| true` de la ejecución. En Windows, comprobar `$p.ExitCode` después de `WaitForExit`.

## Choques con el resto del proyecto

El recorrido a USB descrito en las notas contradice los rótulos y el comportamiento de la tarjeta. La corrección corresponde a la documentación. Los dos botones ya distinguen sus destinos en `10f-jefe-respaldos.png`.

## Lo que está bien

La explicación nueva de Respaldos cabe en dos líneas en la captura adjunta. Se lee completa y distingue las 30 copias de corte de las copias previas a una actualización. El cambio reutiliza la etiqueta con ajuste de línea de la sección (`ConfiguracionSeccion.java:139` y `ConfiguracionSeccion.java:172`).

Para una tienda trasladada desde la 1.0.0, la guía conserva la carpeta de la 1.0.1 y coloca la copia previa a la migración en la ruta `okzo.db` que espera la versión anterior (`README.md:44` y `contexto/05-modulos.md:787`). La revisión del lanzamiento fue estática. La captura acredita el modo claro al tamaño mostrado.