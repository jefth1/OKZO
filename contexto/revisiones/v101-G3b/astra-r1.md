VEREDICTO: CAMBIOS

## Hallazgos

1. [MEDIA] `InicioSeccion.java:94` — El aviso presenta los permisos iniciales como si describieran el acceso actual de cada cajero. En `18f-inicio-revisar-permisos.png` dice que todos pueden registrar entradas y que ninguno ve costos. Al pulsar «Revisar permisos», `18g-inicio-permisos-revisados.png` muestra a Ana con «Ninguno». Además, «Cambiar precios y costos» sí permite verlos (`VistaSeccion.java:67`).
   Por qué importa: El jefe puede pulsar «Entendido» con una idea equivocada de quién puede registrar mercancía o consultar costos.
   Sugerencia: Describir lo que ocurrió al actualizar. Por ejemplo, «Al actualizar, tus cajeros recibieron permiso para consultar productos e inventario, registrar entradas y agregar proveedores. El acceso a costos se concede por separado. En Usuarios puedes revisar los permisos actuales de cada cajero».

2. [MEDIA] `BarraSuperiorController.java:32` — Para un cajero que solo tiene permiso de proveedores, el botón dice «Productos F5» y la barra de destino también dice «Productos». Sin embargo, la única sección que se abre es «Proveedores» (`Seccion.java:55`, `PanelAdministradorController.java:70`).
   Por qué importa: Quien necesita registrar un proveedor no tiene una indicación en Caja de que ese botón lo lleva al directorio. Al entrar, el encabezado anuncia una sección que ni siquiera aparece en su menú.
   Sugerencia: Cuando Proveedores sea el único destino, usar «Proveedores F5» en Caja y «Proveedores» en la barra del panel. Mantener «Caja» como acción de regreso.

3. [BAJA] `InventarioService.java:81` — Si el producto se desactiva mientras el cajero tiene abierta una entrada, el diálogo le indica «reactívalo antes de registrar mercancía». G3b reserva esa acción al jefe.
   Por qué importa: El cajero recibe una instrucción que no puede completar desde Productos.
   Sugerencia: Para el cajero, indicar «El producto está desactivado. Pide al jefe que lo reactive antes de registrar la entrada».

## Choques con el resto del proyecto

La captura `18b-cajero-productos.png` muestra el selector «Mostrar · Activos», mientras que `ProductosSeccion.java:79` de `f74e979` construye los filtros con «Solo por resurtir» y «Ver desactivados». La captura permite comprobar las columnas visibles, pero no el acomodo de los filtros de estos commits. Las siete capturas están en modo claro a 1280 × 800. Queda sin verificación visual el modo oscuro y el tamaño mínimo de 1000 × 640 con letra grande.

## Lo que está bien

- En el recorrido con permisos iniciales, «Productos F5» y «Caja» ocupan el mismo lugar en la barra. El navegador guarda la vista de Caja al salir y recupera esa misma instancia al volver, conservando el ticket. La captura `18a-cajero-caja-con-productos.png` muestra un ticket vacío, así que la conservación de renglones se verificó en `Navegador.java:161` y `Navegador.java:152`.
- Productos muestra el precio de venta y la existencia. En Entrada, el campo de costo empieza vacío y la ayuda aclara que se captura el importe de la factura. Para el cajero sin permiso de costos, el diálogo tampoco ofrece recuperar el último costo. `18b-cajero-productos.png`, `18c-cajero-entrada.png`, `EntradaDialogo.java:95`.
- En Proveedores, «Nuevo proveedor» es la única acción primaria y no aparecen controles para editar o desactivar. Sin permisos, Caja retira el acceso al panel y explica junto al escaneo qué ocurrió al pulsar F5. `18d-cajero-proveedores.png`, `18e-cajero-sin-permisos.png`.