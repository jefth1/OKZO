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
