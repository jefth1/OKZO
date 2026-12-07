VEREDICTO: CAMBIOS

## Hallazgos

1. [ALTA] `core/datos/Restauracion.java:258`, `:263`, `:550`, `:560` y `core/datos/CarpetaDatos.java:111` — La carpeta privada se acepta aunque sea un enlace a otro directorio. La limpieza sigue ese enlace y puede borrar `pendiente.db` y archivos que coincidan con `preparando-*` en el directorio ajeno. Al preparar una copia, `crearPrivada` también puede cambiar los permisos del directorio enlazado.

   Por qué importa: abrir OKZO puede borrar datos ajenos a la restauración sin que el jefe confirme nada.

   Sugerencia: validar que la carpeta sea un directorio real y que su ruta resuelta corresponda al hijo esperado de la carpeta de la base. Aplicar la comprobación antes de preparar, publicar o limpiar, siguiendo el patrón de `core/datos/Traslado.java:312`.

2. [ALTA] `core/datos/Restauracion.java:161`, `:272` y `:286` — La marca solo identifica el nombre del archivo. Si la carpeta de restauración se copia junto a otra base con el mismo nombre en otro directorio, tanto el destino como la huella pasan la validación. La prueba de `RestauracionServiceTest.java:560` solo cambia el nombre en la marca.

   Por qué importa: un respaldo autorizado para una tienda puede sustituir la base de otra con el mismo nombre sin autorización de su jefe.

   Sugerencia: guardar y verificar la ruta completa del destino, resolviendo el directorio padre incluso cuando la base todavía no existe. Agregar una prueba con dos bases llamadas `okzo.db` en directorios distintos.

3. [ALTA] `core/datos/Restauracion.java:446`, `:457`, `:464` y `:493` — Al mover la marca a la carpeta privada, publicar la fase `instalando` dejó de sincronizar el directorio padre de `okzo-reemplazada-*`. Ese directorio se sincroniza después de sustituir la base vigente.

   Por qué importa: ante un corte eléctrico durante el reemplazo, la entrada de la carpeta que conserva la base anterior todavía no tiene garantía de persistencia. Esto deja sin garantía la recuperación de los movimientos posteriores al respaldo elegido.

   Sugerencia: sincronizar también el directorio padre de `okzo-reemplazada-*` antes de publicar la fase `instalando` y antes de sustituir la base vigente. Si falla la sincronización, conservar la base vigente y dejar la restauración pendiente.

## Choques con el resto del proyecto

El primer hallazgo rompe el aislamiento de la limpieza. El segundo permite eludir el rechazo de respaldos de otra tienda. El tercero debilita la garantía de conservar la base anterior ante una interrupción. `contexto/05-modulos.md:411`, `:638`, `:653` y `:667`.

## Lo que está bien

Con directorios ordinarios, `caja` y `caja.db` ya usan carpetas distintas y se conservan los archivos vecinos que coincidían con los nombres anteriores. `RestauracionServiceTest.java:540`.

Revisión estática. El informe existente de Surefire registra 26 pruebas sin fallos ni errores. `target/surefire-reports/com.pos.core.service.RestauracionServiceTest.txt:4`.