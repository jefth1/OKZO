# Revisión de código · 1.0.1 · G1d · ronda 1 (Claude Sonnet)

Leí el diff completo (`git diff 773f7db`, código de producción) más `Navegador`, `VentaService.pausar/pausarAlSalir`,
`Permisos.exigirSesionVigente/usuarioParaSalir`, `UsuarioService.cambiarPin/cambiarContrasena` y `CajaController.alSalir`.
No encontré bugs que pierdan una venta, dejen una sesión válida tras cambiar el secreto o permitan reutilizar una autorización
vieja. Todo lo siguiente es de severidad baja.

## Verificado
- **X de la ventana.** `setOnCloseRequest` corre la misma acción que «Cerrar sesión» (`pausarAlSalir`): ticket vacío → no hace
  nada y la ventana cierra; venta con renglones → queda pausada (usa `usuarioParaSalir` y `exigirAbiertoParaSalir`, que
  toleran baja del usuario); si falla, `consume()` y, con una pantalla encima (Apariencia), `volverAlPanel()` para que se vea el
  aviso de Caja. `antesDeSalir` solo la registra `CajaController` y se limpia en `entrarAlPanel` y `cerrarSesion`, así que no
  queda una acción de Caja viva en el login o en el panel del jefe (la X no puede quedar bloqueada ahí). `Platform.exit()` de la
  pantalla de restauración no pasa por el evento y no lo necesita (el jefe no registra acción).
- **`cambiarSecreto` sube `version_sesion`** en el mismo `UPDATE`, dentro de la transacción de `UsuarioService`; las sesiones
  abiertas fallan en `exigirSesionVigente` y las autorizaciones en `exigirJefeActivo(Autorizacion)`. La versión de la
  autorización se lee dentro de la transacción de `autorizar`, así que no hay hueco entre comprobar la contraseña y leer la
  versión. Los tres usos de `exigirJefeActivo` (cancelar en curso, cancelar pausada, devolución) se actualizaron y el
  `consumir` sigue siendo el último paso.
- **Contraseña propia.** La detección usa `Sesion.usuario().id()`, el cierre pasa por `Navegador.cerrarSesion(aviso)` (misma ruta
  que la X) y el aviso se entrega una sola vez (`tomarAvisoParaElLogin` lo borra al leerlo).

## Hallazgos
1. (baja) `UsuariosSeccion.java:139`: se ignora el valor de `Navegador.cerrarSesion(aviso)`. Hoy el panel del jefe no registra
   acción previa, así que siempre devuelve true; pero si algún día la registra y falla, la contraseña ya cambió y la sesión
   queda abierta e inválida sin ningún mensaje (y se salta `confirmar(recargar(), …)`). Corrección: si devuelve false, caer a
   `confirmar(recargar(), r.aviso())`.
2. (baja) `UsuarioDAO.java:18-19`: quedaron dos Javadoc seguidos (el viejo «limpia los intentos fallidos y el bloqueo» y el
   nuevo). Solo el último se asocia al método; borrar el viejo.
3. (baja) `LoginController.java:72-79`: `.map(avisoDeRestauracion).or(tomarAvisoParaElLogin)` deja sin consumir el aviso de
   `Navegador` si hubiera también uno de restauración. No ocurre en la práctica (la restauración solo se resuelve al arrancar y
   el aviso de `Navegador` solo después de iniciar sesión), pero un `tomarAvisoParaElLogin()` incondicional que limpie ambos
   evitaría un aviso viejo en un login posterior. Además la etiqueta se llama `avisoRestauracion` y ahora sirve para ambos: un
   nombre general (`avisoInicial`) sería más claro.
4. (baja, estilo) Nombres totalmente calificados en línea (`com.pos.core.session.Sesion`, `com.pos.app.Navegador`,
   `java.util.Optional`) en `UsuarioDialogo`, `UsuariosSeccion` y `Navegador`; mejor con `import`, como el resto de cada archivo.
5. (baja, pruebas) Las pruebas cubren los tres escenarios principales. Falta una para `Autorizacion` de un jefe que se desactiva
   y reactiva (también sube la versión) y para `cerrarSesion(aviso)` cuando `antesDeSalir` devuelve false (el aviso no debe
   quedar pendiente: hoy es correcto porque se asigna después de la comprobación).

Veredicto: APROBADO
