# Respuesta a Sonnet r1 · G3b (notas aplicadas tras la aprobación)

Commit «G3b: notas de Sonnet r1».

- **[BAJA] La barra lee la base sin `try/catch`:** corregido con `actualizarCambiarPantalla`. Si los permisos no se
  pueden leer, la barra no ofrece el botón y la caja carga igual; F5 los vuelve a revisar y explica qué pasó.
- **[BAJA] La barra no se actualiza a media jornada:** corregido. La barra se vuelve a evaluar cada vez que su raíz
  vuelve a mostrarse (`sceneProperty`): al regresar a Caja desde el panel, desde Apariencia o al cargarla.
- **[BAJA] `CatalogoService` entregaba costos:** corregido. `porCodigo` y `buscar` devuelven los productos sin costo
  para todos, porque Caja no lo usa: la venta toma el costo de la base al cobrar.
- **[BAJA] V11 ampliada después de G3a:** no aplica. La rama `version-1.0.1` no se ha entregado ni etiquetado, y
  ninguna tienda tiene una base con la V11 de G3a. Si alguna vez hiciera falta, iría en V12.
- **[INFO] Javadoc duplicado en `CategoriaService.listar`** y **Javadoc de `entrada`:** corregidos.
- **[INFO] El cajero puede ver desactivados en Productos:** se deja así. Le sirve para entender por qué un producto
  ya no sale en Caja, y no puede reactivarlo.

## Respuesta a Astra y Sol (r1)
- **[MEDIA] El aviso de permisos parecía describir el acceso actual:** corregido. Ahora dice: «Al actualizar, tus
  cajeros recibieron permiso para ver productos e inventario, registrar entradas y agregar proveedores; los costos se
  permiten aparte. Lo que puede hacer hoy cada uno se ve en Usuarios…».
- **[MEDIA] Con solo «Proveedores», el panel se llamaba «Productos»:** corregido con
  `Seccion.nombreDelPanelDeLaSesion()`. En Caja dice «Proveedores  F5» y la barra del panel dice «Proveedores». Lo
  prueban las capturas 18d2 y 18d3.
- **[BAJA/MEDIA] Mensajes que pedían al cajero lo que no puede hacer:**
  - una entrada con el producto desactivado dice «pide al jefe que lo reactive»;
  - un proveedor repetido dice «Ya hay un proveedor con ese nombre. Si no lo ves en la lista, pide al jefe que lo
    revise.», sin revelar que está desactivado. Está probado.
- **[Sol MEDIA] Permiso y consulta en lecturas separadas:** corregido. `CategoriaService.listar` e
  `InventarioService.proveedores` comprueban el permiso dentro de la misma `bd.enLectura`.
- **[Sol BAJA] Volver a Caja sin atajo:** corregido. En el panel (jefe y cajero), F5 vuelve a Caja y el botón dice
  «Caja  F5».
