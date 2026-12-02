## Alcance de la sección "seccionD" (Jefe: usuarios, proveedores, clientes y configuración)
Revisa contra `contexto/05-modulos.md` (Módulo 3 y "Decisiones técnicas (Sección D)"), `02-arquitectura.md`,
`03-ui.md` y `04-ux-seguridad.md`. La sección C (productos, inventario) ya está aprobada; Reportes y Cortes siguen
como "próximamente" (sección E) y NO son parte de esta revisión.

Revisión en **nivel medio** (decisión del dueño para ahorrar uso): reporta solo lo que de verdad importa.

Archivos:
- Datos: `db/migraciones/V5__directorio.sql`, `core/model/Contacto.java`, `core/dao/DirectorioDAO*.java`,
  `core/dao/UsuarioDAO*.java` (listarTodos, cambiarSecreto, cambiarActivo, contarJefesActivos, existeNombre en Java),
  `core/dao/ReglaAlcoholDAO*.java` (guardarHorario, días de ley seca), `core/model/Evento.java`.
- Servicios: `core/service/UsuarioService.java` (métodos del jefe), `DirectorioService.java`, `TiendaService.java`;
  `app/Contenedor.java`.
- Pantalla: `modulos/administrador/secciones/UsuariosSeccion.java`, `DirectorioSeccion.java`,
  `ConfiguracionSeccion.java`; `modulos/administrador/dialogos/UsuarioDialogo.java`, `ContactoDialogo.java`;
  `Seccion.java`, `PanelAdministradorController.java`; `css/base.css` (`.tarjeta-configuracion`).
- Pruebas: `JefeAdministracionTest`, `VistasTest.jefeUsuariosDirectorioYConfiguracion`, `MigracionesTest` (versión 5).

Capturas: `10-jefe-usuarios`, `10b-jefe-proveedores`, `10c-jefe-clientes` (oscuro), `10d-jefe-configuracion`,
`10e-jefe-configuracion-1000x640` (letra 20, táctil).
