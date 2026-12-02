# Alcance · Sección E2 (Jefe: exportar a Excel e importar inventario)

Revisa **solo** lo de esta sección (decisiones en `contexto/05-modulos.md`, "Decisiones técnicas (Sección E2…)").
La importación de inventario la pidió el dueño; las reglas de negocio de la importación son propuesta de Opus.

Archivos principales:
- `pom.xml` (poi-ooxml 5.3.0, log4j-to-slf4j + slf4j-nop), `core/util/LibroExcel.java`, `core/model/Unidad.etiqueta`.
- `core/service/ExcelService.java`, `core/service/ImportacionService.java`, `ReporteService.ventasDetalladas`,
  `core/dao/ReporteDAO(SQLite)` (tickets y renglones), `Evento` (EXPORTACION_EXCEL, IMPORTACION_INVENTARIO),
  `Contenedor`.
- Pantallas: `modulos/comun/Archivos.java`, `modulos/administrador/dialogos/ImportarDialogo.java`,
  `VistaSeccion.exportar`, botones en `ProductosSeccion`, `InventarioSeccion`, `ReportesSeccion`, `CortesSeccion`.
- Pruebas: `JefeExcelTest`, `VistasTest.jefeExcelImportarYExportar` (capturas `12-*`).

Capturas: `12-jefe-importar-vista-previa`, `12b-jefe-importar-listo`, `12c-jefe-exportar-productos`,
`12d-jefe-importar-1000x640`.
