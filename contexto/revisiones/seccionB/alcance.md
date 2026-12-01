## Alcance de la sección "seccionB" (pantalla de Caja)
Revisa la interfaz del Módulo 2 contra `contexto/05-modulos.md` (Módulo 2), `03-ui.md` y `04-ux-seguridad.md`.
Los servicios (sección A) ya están revisados; aquí importa que la pantalla los use bien y que el flujo del cajero
sea rápido, con teclado y sin callejones sin salida.

Archivos de la sección:
- `src/main/resources/com/pos/vistas/trabajador/panel-trabajador.fxml`
- `src/main/java/com/pos/modulos/trabajador/CajaController.java`
- `src/main/java/com/pos/modulos/comun/Dialogo.java` (base de diálogos como capa; regla en `02-arquitectura.md` §9)
- `src/main/java/com/pos/modulos/trabajador/dialogos/*` (apertura, cantidad/peso, búsqueda, cobro, nota, pausadas,
  autorización del jefe, devolución, ventas del día, corte)
- `src/main/resources/com/pos/css/base.css` (sección "Caja (Módulo 2)")
- `Navegador.alSalir` (pausar la venta en curso al cerrar sesión), `Unidad.leer`
- `src/test/java/com/pos/app/VistasTest.java` (`cajaConVentaCobroYCorte`)

Capturas: `7-caja-venta`, `7b-caja-cobro`, `7c-caja-corte-verano`, `4-caja-ana-otono-oscuro` (con apertura de caja).
