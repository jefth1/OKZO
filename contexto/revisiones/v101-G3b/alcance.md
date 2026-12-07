# Alcance · 1.0.1 · G3b: el cajero ve, registra entradas, ajusta y agrega proveedores

Revisa los commits `f0e9901` («G3b: el cajero cuida los productos») y `f74e979` (notas de Sonnet), con `git show f0e9901 f74e979`. El detalle está en
`contexto/05-modulos.md`, en la nota «Hecho (G3b)» de la sección G3, y la regla nueva en `contexto/04-ux-seguridad.md`
(reglas 3 y 4).

## Qué entra
- **Servicios:**
  - `Permisos.exigir` en productos, categorías, inventario y proveedores;
  - `Permisos.veCostos`, `paraVer` y `sinCosto`;
  - `DirectorioService` con el permiso de ver y agregar;
  - la entrada de un cajero sin costos no cambia el costo del catálogo.
- **V11 y aviso:** V11 agrega `tienda.revisar_permisos`; `TiendaService.hayQueRevisarPermisos` y
  `permisosRevisados` sostienen el aviso en Inicio del jefe.
- **Navegación:**
  - `Seccion.permitidas` y `hayPanelParaLaSesion`;
  - `PanelAdministradorController` solo con las secciones permitidas;
  - `Navegador.irAlPanel` (antes `irAlPanelDelJefe`);
  - en la barra, «Productos  F5»; en Caja, F5.
- **Pantallas:**
  - `VistaSeccion.puede` y `veCostos`;
  - Productos, Inventario y Proveedores ocultan lo que el cajero no puede hacer;
  - `EntradaDialogo` sin costos para él;
  - `InicioSeccion` con el aviso de permisos.
- **Pruebas:**
  - `CajeroCuidaProductosTest`;
  - `MigracionesTest` (bandera de aviso);
  - `VistasTest.elCajeroCuidaLosProductosConSusPermisos`.
- **Capturas `18a` a `18g`:**
  - 18a: Caja con «Productos  F5»;
  - 18b: Productos del cajero;
  - 18c: su entrada;
  - 18d: Proveedores;
  - 18e: cajero sin permisos;
  - 18f: el aviso en Inicio del jefe;
  - 18g: tras «Revisar permisos».

## Qué todavía no entra (G3c)
- Alta y edición de productos por el cajero, con validación por campo, y las altas «Por aprobar».
- «Cambiar precios y costos» desde la edición. Hoy ese permiso solo deja **ver** costos y actualizar el costo al
  registrar una entrada.

## Preguntas para los revisores
- ¿Hay alguna ruta por la que el cajero reciba costos o haga algo del jefe?
- ¿La navegación Caja ↔ Productos del cajero conserva el ticket y se entiende?
