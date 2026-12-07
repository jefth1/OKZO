VEREDICTO: CAMBIOS

## Hallazgos

1. [MEDIA] `ProductoService.java:186`, `ProductoDialogo.java:154` — La aprobación puede registrar un costo que el jefe dejó en blanco. El servicio recupera el costo original del alta cuando el costo revisado es cero. Si cambió la unidad, puede registrar como costo por kilo un importe capturado por pieza.  
   Por qué importa: el historial de inventario puede mostrar un costo distinto del que el jefe vio y confirmó.  
   Sugerencia: guardar el costo confirmado para la unidad final. Si se ofrece reutilizar el del alta, mostrar su unidad de origen y pedir confirmación explícita.

2. [MEDIA] `ProductoDialogo.java:184`, `ProductoDialogo.java:238`, `ProductoDialogo.java:257`, `Dialogo.java:103` — Se puede aprobar con Enter desde el nombre o el precio mientras la casilla de alcohol está fuera de la vista. En 19e, el botón «Aprobar» ya está visible y la casilla queda debajo del área desplazable.  
   Por qué importa: una clasificación incorrecta puede dejar el producto vendible fuera del horario permitido o en un día de ley seca.  
   Sugerencia: mostrar la clasificación junto al precio y la unidad, y hacer que Enter desde los campos lleve a la revisión final antes de aprobar.

3. [MEDIA] `ProductosSeccion.java:147`, `ProductosSeccion.java:187`, `ProductosSeccion.java:237` — «Revisar productos» conserva la última categoría elegida en Productos. Inicio cuenta los pendientes de todas las categorías, pero el enlace puede abrir una lista vacía si las propuestas pertenecen a otra categoría.  
   Por qué importa: el jefe puede volver a Inicio y seguir viendo un pendiente que el enlace nunca le muestra.  
   Sugerencia: al entrar desde el aviso, restablecer también «Todas las categorías».

4. [MEDIA] `ProductoDialogo.java:445`, `ProductoDialogo.java:482`, `ConexionBD.java:108` — Un fallo de SQLite durante el alta, la edición o la aprobación sale del manejador sin mostrar un mensaje en el diálogo.  
   Por qué importa: el usuario conserva el formulario abierto sin saber si la acción se guardó o si debe reintentar.  
   Sugerencia: capturar `DatosException` alrededor de la llamada al servicio, conservar lo capturado y mostrar un mensaje de reintento. Mantener la actualización de la lista fuera de ese manejo para distinguir un fallo de guardado de un fallo de recarga.

5. [BAJA] `ProductosSeccion.java:251`, `ProductosSeccion.java:296`, `ProductoService.java:176` — Reactivar una propuesta rechazada muestra «ya se puede vender», aunque sigue pendiente. Mientras está desactivada, la lista ofrece «Revisar y aprobar», acción que el servicio rechaza.  
   Por qué importa: el jefe recibe instrucciones contradictorias al recuperar una propuesta.  
   Sugerencia: indicar que reactivar devuelve la propuesta a «Por aprobar» y ofrecer la aprobación cuando vuelva a estar activa.

## Choques con el resto del proyecto

La tabla de G3 aún omite el proveedor habitual, aunque la nota de implementación y el servicio ya lo incluyen en «Alta y edición». La descripción de la casilla tampoco dice que el permiso permite marcar como alcohólico un producto existente, una acción que afecta de inmediato su disponibilidad en Caja. `contexto/05-modulos.md:591`, `contexto/05-modulos.md:687`, `Permiso.java:21`, `ProductoService.java:284`.

## Lo que está bien

- La edición relee los permisos dentro de la transacción, conserva el importe del costo oculto y rechaza que un cajero quite la marca de alcohol. La aprobación exige una sesión vigente del jefe. `ProductoService.java:174`, `ProductoService.java:210`, `ProductoService.java:225`, `ProductoService.java:281`, `Permisos.java:151`.
- Caja, Inventario e Importación bloquean las propuestas pendientes. Al aprobar, la entrada se atribuye al cajero que recibió la mercancía y la bitácora al jefe que aprobó, en una sola transacción. `CatalogoService.java:33`, `ProductoDAOSQLite.java:72`, `VentaService.java:378`, `InventarioService.java:83`, `InventarioService.java:135`, `ImportacionService.java:323`, `ProductoService.java:173`.
- El formulario de alta explica qué revisará el jefe, el Enter del lector avanza del código al nombre y la edición distingue los campos bloqueados. `ProductoDialogo.java:181`, `ProductoDialogo.java:242`, `ProductoDialogo.java:251`, `ProductoDialogo.java:270`.

Revisión estática de `18eb8ec` y `0446c87`, contrastada con las capturas adjuntas. Las referencias corresponden a `0446c87`. No ejecuté pruebas.