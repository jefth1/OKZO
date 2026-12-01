## Alcance de la sección "seccionC" (Jefe: productos, categorías e inventario)
Revisa la sección C del Módulo 3 contra `contexto/05-modulos.md` (Módulo 3 y "Decisiones técnicas (Sección C)"),
`02-arquitectura.md`, `03-ui.md` y `04-ux-seguridad.md`. Es la primera parte del panel del jefe: incluye datos,
servicios y pantallas. Las secciones marcadas como "próximamente" (proveedores, clientes, usuarios, reportes,
cortes, configuración) NO son parte de esta revisión; solo que se vean bien y digan cuándo llegan.

Archivos de la sección:
- Datos: `src/main/resources/db/migraciones/V4__inventario.sql`, `core/model/Inventario.java`,
  `core/dao/CategoriaDAO*.java`, `core/dao/ProveedorDAO*.java`, `core/dao/ProductoDAO*.java` (métodos de
  "Administración (jefe)" y `moverExistencia` con costo y proveedor), `core/model/Evento.java`.
- Servicios: `core/service/CategoriaService.java`, `ProductoService.java`, `InventarioService.java`;
  `app/Contenedor.java`.
- Pantalla: `vistas/administrador/panel-administrador.fxml`, `modulos/administrador/*` (controlador, `Seccion`,
  `PanelJefe`), `modulos/administrador/secciones/*`, `modulos/administrador/dialogos/*`,
  `modulos/comun/Tablas.java`, `modulos/comun/Elegible.java`, `css/base.css` (sección "Jefe (Módulo 3)" y
  `.table-cell`), `core/tema/Estacion.java` (aviso claro más oscuro).
- Pruebas: `src/test/java/com/pos/core/service/JefeCatalogoTest.java`, `VistasTest.jefeCatalogoEInventario`,
  `ContrasteTest` (aviso sobre renglón elegido), `MigracionesTest` (versión 4).

Capturas: `9-jefe-inicio-menu`, `9b-jefe-productos`, `9c-producto-editar`, `9d-jefe-pestanas-ajuste` (Verano),
`9e-jefe-inventario-historial`, `9f-jefe-tarjetas` (Invierno oscuro), `9g-jefe-categorias`,
`9h-jefe-productos-1000x640` (letra 20, táctil).
