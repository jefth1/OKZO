# Alcance · 1.0.1 · G3c: altas y edición del cajero, aprobación del jefe

Revisa los commits `18eb8ec` («G3c: el cajero da de alta y edita; el jefe aprueba») y `0446c87` (notas de Sonnet), con `git show 18eb8ec 0446c87`. El
detalle está en `contexto/05-modulos.md`, en la nota «Hecho (G3c)» de la sección G3.

## Qué entra
- **V12:** `productos.por_aprobar` y la tabla `altas_pendientes`.
- **Modelo y DAO:** `Producto.porAprobar` y `aLaVenta()`; `AltaPendiente`; `ProductoDAO.guardarAltaPendiente`,
  `altaPendiente`, `aprobar` y `contarPorAprobar`.
- **`ProductoService`:**
  - `crear` del cajero queda por aprobar, con lo que llegó pendiente;
  - `editar` valida cada campo con su permiso y conserva el costo que el cajero no ve;
  - `aprobar` (nuevo, del jefe);
  - `altaPendiente` y `porAprobar`;
  - `proveedores` y `unidadFija` para quien puede editar.
- **`Permisos`:** `puede` y `exigirAlguno`.
- **Caja:** `CatalogoService` y `VentaService` no venden lo que está por aprobar.
- **Inventario e importación:** `InventarioService` (entrada y ajuste) e `ImportacionService` lo rechazan.
- **Pantallas:**
  - `ProductoDialogo` con `Alcance` (lo que puede cambiar quien lo abre) y el modo «Revisar y aprobar»;
  - `ProductosSeccion`: botones según permiso, filtro «Solo por aprobar», «Revisar y aprobar»;
  - `CeldasProducto`: marca «Por aprobar»;
  - `InventarioSeccion`: sin entrada ni ajuste para un producto por aprobar;
  - `InicioSeccion`: aviso «N productos por aprobar»;
  - `PanelJefe.irA(seccion, preparar)`.
- **Pruebas:** `CajeroDaDeAltaProductosTest` (12 pruebas) y `VistasTest.elCajeroDaDeAltaYElJefeAprueba`.
- **Capturas `19a` a `19f`:**
  - 19a: alta del cajero;
  - 19b: la lista con «Por aprobar»;
  - 19c: el cajero edita un producto con alcohol sin permiso de precios;
  - 19d: aviso en Inicio;
  - 19e: «Revisar y aprobar»;
  - 19f: aprobado.

## Decisiones que conviene revisar
- El proveedor habitual entra con «Alta y edición de productos» (la tabla del plan decía «nombre, código, categoría y
  mínimo»).
- En un producto por aprobar, el cajero con «Alta y edición» puede corregir su precio y su unidad propuestos sin
  «Cambiar precios y costos»: el jefe los revisa al aprobar.
- El movimiento de entrada al aprobar lleva al cajero que recibió la mercancía, no al jefe. El jefe queda en la
  bitácora (`PRODUCTO_APROBADO`).
- Desactivar un producto por aprobar es rechazarlo: se queda marcado, pero no cuenta en el aviso de Inicio.

## Preguntas para los revisores
- ¿Hay alguna ruta por la que un cajero cambie un campo sin su permiso, quite la marca de alcohol, vea un costo o
  venda un producto por aprobar?
- ¿El formulario deja claro qué puede cambiar el cajero y qué revisa el jefe?
