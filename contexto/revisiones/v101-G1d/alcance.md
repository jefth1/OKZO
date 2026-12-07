# Alcance · 1.0.1 · G1d (cerrar la ventana y cambiar el secreto)

Revisa **solo** lo de esta subsección. El plan aprobado está en `contexto/05-modulos.md`, «Versión 1.0.1»:
- G1.2: cerrar la ventana (X) guarda la venta.
- G1.7: cambiar el PIN o la contraseña cierra las sesiones y anula las autorizaciones.

Cada punto tiene su nota «*Hecho:*» con lo implementado. G1a, G1b y G1c ya fueron aprobados. Nada de G2 ni G3 está
todavía; la caja del jefe es G2.

Cambios: **`git diff 773f7db`** (sin commit en el árbol).

- **Cerrar la ventana:** `app/Navegador.java`:
  - `setOnCloseRequest` en `iniciar` llama a `guardarAntesDeCerrar()`. Si no se pudo guardar, el evento se consume y
    se regresa a la caja si había una pantalla encima.
  - `cerrarSesion(String aviso)` y `tomarAvisoParaElLogin()`.
  - La acción de Caja que pausa la venta ya existía (`CajaController.alSalir`, la misma de «Cerrar sesión»).
- **Cambiar el secreto:**
  - `core/dao/UsuarioDAO(SQLite).cambiarSecreto` sube `version_sesion`.
  - `core/service/AuthService.java`: `Autorizacion` guarda `versionJefe`.
  - `core/service/Permisos.exigirJefeActivo(Autorizacion)` compara esa versión. Lo llaman `VentaService` (cancelar
    la venta en curso o una en pausa) y `DevolucionService`.
- **Contraseña propia:**
  - `modulos/administrador/dialogos/UsuarioDialogo.java`: la ayuda «Al guardar se cierra tu sesión…».
  - `modulos/administrador/secciones/UsuariosSeccion.java`: al guardar la contraseña propia se cierra la sesión con
    un aviso.
  - `modulos/login/LoginController.java`: muestra el aviso una sola vez.
- **Pruebas:**
  - `JefeAdministracionTest.cambiarElPinCierraLaSesionAbiertaDelCajero` y
    `cambiarSuPropiaContrasenaCierraLaSesionDelJefe`.
  - `VentaServiceTest.unaAutorizacionDadaAntesDeCambiarLaContrasenaDelJefeYaNoVale`.
  - `VistasTest.cerrarLaVentanaPausaComoCerrarSesionYSiNoSePuedeNoSeCierra` y
    `elJefeCambiaSuContrasenaYVuelveAlLoginConUnAviso`.
  - La suite completa pasa: 330 pruebas.

Capturas: `13a-contrasena-propia` (diálogo con la ayuda) y `13b-login-contrasena-cambio` (login con el aviso).
