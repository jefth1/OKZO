VEREDICTO: CAMBIOS

## Hallazgos

1. [ALTA] `core/datos/Restauracion.java:221`, `:263` y `core/datos/Traslado.java:218` — La conexión exclusiva se cierra antes de apartar la base vigente. El apartado mide, copia y borra la base y su WAL después de soltar el bloqueo. Además, `sePuedeReemplazar` permite apartar una base que ya era legible si al tomar la exclusividad ocurre un `SQLException`.

   Por qué importa: otro proceso puede escribir entre la comprobación y el apartado. La copia guardada puede omitir esos movimientos o quedar desincronizada de su WAL.

   Sugerencia: mantener la exclusividad desde la última revisión hasta dejar la base anterior apartada y protegida de nuevas escrituras. Si falla la apertura exclusiva de una base legible, conservar la restauración pendiente y explicar el motivo.

2. [ALTA] `core/datos/Restauracion.java:222`, `core/datos/Arranque.java:112` y `:146` — Cuando la inspección de lectura funciona pero SQLite rechaza la apertura exclusiva, `instalarSiHay` devuelve el mismo resultado que cuando no hay restauración pendiente. La decisión normal puede abrir la base vigente y llegar al login sin mostrar el aviso de bloqueo.

   Por qué importa: la tienda puede volver a operar mientras sigue pendiente un reemplazo. En el próximo arranque que consiga instalarlo, las ventas y los cortes hechos entretanto quedarán fuera de la base activa.

   Sugerencia: devolver un resultado explícito de restauración aplazada e impedir la apertura normal mientras siga pendiente. Probar el arranque completo con una conexión que permita leer la base en WAL pero impida cambiar el diario a `DELETE`.

3. [ALTA] `core/datos/Restauracion.java:212` y `:237`, `core/datos/InspectorBase.java:95` y `core/db/Migraciones.java:54` — La verificación al instalar admite una copia pendiente truncada a cero bytes. El inspector la considera vacía pero completa para la versión 0, y el instalador puede ponerla en el lugar de la base vigente. Si falta la copia pendiente, da por hecho que ya se movió y registra éxito sin comprobar qué archivo quedó como vigente.

   Por qué importa: OKZO puede apartar una base sana e instalar un archivo vacío, o avisar que restauró la tienda aunque siga intacta la base anterior. La prueba de `RestauracionServiceTest.java:269` acepta el segundo resultado con solo crear la marca.

   Sugerencia: exigir una copia no vacía, del esquema preparado y con tienda y jefe activo. Registrar una identidad verificable de la copia y comprobarla en la ruta vigente antes de dar por terminada una instalación interrumpida. Agregar pruebas con la copia vacía y con la marca sola.

4. [MEDIA] `core/service/RestauracionService.java:380`, `:389` y `modulos/login/RestaurarRespaldoController.java:237` — Para un respaldo de 1.0.0, la confirmación muestra y pide transcribir el nombre que trae el archivo. Aunque el nombre sea distinto al de la tienda vigente, el servicio le asigna el identificador de esta. La prueba en `RestauracionServiceTest.java:232` cubre la transcripción y la asignación, pero no comprueba la coincidencia entre tiendas.

   Por qué importa: el jefe puede copiar correctamente el texto de la pantalla y sustituir su tienda por la de un archivo antiguo elegido por error. La diferencia de nombres nunca se señala.

   Sugerencia: mostrar los nombres de origen y destino y señalar cuando difieren. Si se admiten respaldos anteriores a un cambio de nombre, pedir una confirmación específica para ese caso.

5. [BAJA] `modulos/login/RestaurarRespaldoController.java:323`, `app/Navegador.java:72` y `modulos/administrador/PanelAdministradorController.java:63` — «Volver» desde el asistente abierto en Configuración construye otro panel y aterriza en Inicio.

   Por qué importa: el jefe pierde su lugar en Configuración → Respaldos y tiene que buscar de nuevo la tarjeta para reintentar.

   Sugerencia: conservar el panel de origen y devolver el foco a «Restaurar un respaldo…», como hace el navegador al volver del asistente de apariencia.

## Choques con el resto del proyecto

- Los hallazgos 1 a 3 afectan la sustitución recuperable de G1.5 y la regla de conservar la restauración pendiente con su aviso cuando la base vigente está ocupada o inaccesible. `contexto/05-modulos.md:411` y `:648`

## Lo que está bien

El servicio exige sesión y contraseña de jefe desde Configuración y rechaza la confirmación con turno abierto. Recuperación aplica el bloqueo tras cinco fallos y lo conserva al volver a preparar la copia. La pantalla limpia la contraseña al enviarla e impide el doble envío. Las capturas muestran la advertencia sobre ventas, inventario y credenciales antes de confirmar. `core/service/RestauracionService.java:271`, `:336` y `modulos/login/RestaurarRespaldoController.java:254`

Revisión estática del código y las capturas. Los informes existentes de Surefire registran 18 pruebas de restauración, 6 de migraciones y 22 de vistas sin fallos. No ejecuté Maven ni modifiqué archivos.