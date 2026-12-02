# Alcance · Sección E1 (Jefe: Inicio con ventas, Reportes y Cortes de caja)

Revisa **solo** lo de esta sección (decisiones en `contexto/05-modulos.md`, "Decisiones técnicas (Sección E1…)").
La exportación a Excel es la sección E2 (aún no existe): no la pidas aquí.

Archivos principales:
- Datos: `src/main/resources/db/migraciones/V6__reportes.sql`, `core/dao/ReporteDAO(SQLite).java`,
  `core/dao/VentaDAOSQLite.java` (costo congelado al cobrar), `core/dao/TurnoDAOSQLite.java` (mapeo compartido).
- Modelo y servicio: `core/model/Reportes.java`, `core/service/ReporteService.java`, `TurnoService.detalle`.
- Pantallas: `modulos/administrador/secciones/{InicioSeccion, ReportesSeccion, CortesSeccion, SelectorPeriodo,
  Indicador}.java`, `modulos/comun/CampoFecha.java` (y su uso en `ConfiguracionSeccion`), `Seccion`,
  `PanelAdministradorController`, `base.css` (bloque "sección E").
- Pruebas: `JefeReportesTest`, `VistasTest.jefeInicioReportesYCortes` (capturas `11-*`).

Capturas: `11-jefe-inicio`, `11b-jefe-reportes-mas-vendidos`, `11c-jefe-reportes-rango`, `11d-jefe-cortes`,
`11e-jefe-reportes-1000x640`. La base de las pruebas es compartida: las cifras incluyen ventas de otras pruebas.
