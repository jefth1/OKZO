VEREDICTO: CAMBIOS

## Hallazgos

1. [MEDIA] `InicioSeccion.java:94` — El aviso de actualización presenta los permisos iniciales como si fueran los permisos vigentes de todos los cajeros. La captura 18f afirma que todos pueden registrar entradas y que ninguno ve costos. En 18g, Ana figura con «Ninguno», y `Permisos.java:190` permite ver costos a quien recibió ese permiso.  
   Por qué importa: El jefe puede descartar el aviso con «Entendido» sin saber qué acceso tiene realmente cada cajero.  
   Sugerencia: Describir qué permisos concedió la actualización por omisión e indicar que en Usuarios se consulta el acceso vigente de cada persona.

2. [MEDIA] `BarraSuperiorController.java:32` — Si el cajero solo tiene «Proveedores», el botón de Caja y el encabezado del panel dicen «Productos», aunque el único destino es Proveedores (`Seccion.java:55`, `PanelAdministradorController.java:70`).  
   Por qué importa: Desde Caja, el cajero que necesita dar de alta un proveedor no tiene cómo deducir adónde ir.  
   Sugerencia: En ese caso, usar «Proveedores F5» en Caja y «Proveedores» en el encabezado.

3. [MEDIA] `DirectorioService.java:117` — Al intentar agregar un proveedor desactivado, el alta devuelve el nombre guardado, indica que está desactivado y le dice al cajero que lo reactive. El directorio del cajero solo lista activos y reactivar exige ser jefe (`DirectorioService.java:41`, `DirectorioService.java:88`).  
   Por qué importa: El alta revela el estado de un registro fuera del directorio del cajero y le da una instrucción que no puede seguir.  
   Sugerencia: Conservar la validación de duplicados y dar al cajero un mensaje que le indique pedir al jefe que revise el nombre. Reservar el detalle y la acción de reactivar para el jefe.

4. [MEDIA] `CategoriaService.java:27` e `InventarioService.java:210` — El listado de categorías y el selector de proveedores comprueban el permiso y consultan el DAO en lecturas separadas.  
   Por qué importa: Si se revoca el permiso entre ambas lecturas, el servicio puede entregar datos consultados después de la revocación.  
   Sugerencia: Envolver cada comprobación y su consulta en la misma `bd.enLectura`, como ya hace `DirectorioService.java:41`.

5. [BAJA] `PanelAdministradorController.java:64` — F5 abre el panel desde Caja. Para regresar, el cajero debe llegar al botón «Caja», que carece de atajo (`CajaController.java:256`, `BarraSuperiorController.java:35`).  
   Por qué importa: Volver al escaneo exige recorrer los controles desde la sección en uso.  
   Sugerencia: Habilitar y anunciar «Caja F5» en el panel del cajero cuando no haya un diálogo abierto.

## Choques con el resto del proyecto

Las dos consultas del hallazgo 4 incumplen la regla de validar el permiso delegado dentro de la misma transacción que la operación (`contexto/04-ux-seguridad.md:30`).

## Lo que está bien

- Caja conserva la misma vista y el mismo ticket al ir al panel y volver. Al regresar, el foco vuelve al escaneo si no hay un diálogo abierto (`Navegador.java:145`, `Navegador.java:159`, `CajaController.java:70`, `CajaController.java:99`).
- La revisión estática de `f0e9901` y `f74e979` confirmó que las rutas revisadas filtran los costos del catálogo, del historial y de los avisos de inventario antes de entregarlos al cajero sin permiso. La entrada guarda el costo de la factura en el movimiento, y el ajuste delegado registra al actor y el motivo en la misma transacción (`CatalogoService.java:24`, `ProductoService.java:64`, `InventarioService.java:93`, `InventarioService.java:165`, `InventarioService.java:179`, `InventarioService.java:256`).
- Las altas y ediciones de productos, los cambios de estado de proveedores y el cierre del aviso de permisos conservan la autorización de jefe en el servicio (`ProductoService.java:97`, `ProductoService.java:127`, `DirectorioService.java:88`, `TiendaService.java:81`).