# Alcance · 1.0.1 · G2a (caja del jefe)

Revisa **solo** lo de esta subsección. El plan aprobado está en `contexto/05-modulos.md`, «Versión 1.0.1», punto G2.1
(Caja del jefe); lo implementado está en su nota «*Hecho (G2a)*». G1 ya está aprobado. El resto de G2 (corte,
impresión, cambio grande, precio al reanudar, F2 y horario de alcohol) viene después.

Cambios: **`git diff 86e5a75`** (sin commit en el árbol).

- **Navegación:**
  - `app/Navegador.java`: `irACaja`, `irAlPanelDelJefe`, `ponerRaiz`, `AL_VOLVER`, `irADondeEstaElAviso`,
    `vistaEnCarga`, y lo que cambia en `entrarAlPanel`, `cerrarSesion`, `guardarAntesDeCerrar` y `cargar`.
  - `vistas/comun/barra-superior.fxml` y `BarraSuperiorController`: el botón «Caja» / «Panel del jefe», solo para el
    jefe.
  - `PanelAdministradorController` y `CajaController`: su `AL_VOLVER`.
  - `AperturaDialogo`: «Panel del jefe».
- **Confirmación del jefe:**
  - `core/service/AuthService.java`: `confirmarComoJefe`, y en `Autorizacion` los nuevos `propia` y `notaBitacora`.
  - `Permisos.exigirJefeActivo`: comprueba la autorización propia.
  - `VentaService` y `DevolucionService`: la nota en la bitácora.
  - `modulos/trabajador/dialogos/AutorizacionDialogo.java`: el modo jefe.
- **Pruebas:**
  - `VentaServiceTest.elJefeVendeEnSuCajaYCancelaConfirmandoSinContrasena` y
    `unCajeroNoPuedeConfirmarComoJefeNiUsarUnaConfirmacionAjena`.
  - `VistasTest.elJefeVendeEnSuCajaYVuelveAlPanelSinPerderElTicket`: va del panel a la caja, regresa con el mismo
    ticket, cancela con la confirmación y comprueba que la X desde el panel deja la venta en pausa.
  - La suite completa pasa: 337 pruebas.

Capturas: `14a-jefe-caja` y `14b-jefe-confirma-cancelar`.
