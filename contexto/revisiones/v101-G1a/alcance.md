# Alcance · 1.0.1 · G1a (arranque seguro)

Revisa **solo** lo de esta subsección. El plan aprobado está en `contexto/05-modulos.md`, «Versión 1.0.1», G1.1 (una
sola instancia y traslado de la base, con el orden «Al arrancar») y la parte de G1.3 sobre base de una versión más
nueva y base dañada; las decisiones técnicas en «Decisiones técnicas (G1a · arranque seguro)». Los respaldos y la
restauración (G1b) aún **no** están: la recuperación solo ofrece empezar de cero o salir.

Archivos (sin cambios en `git diff` fuera de estos):
- `core/datos/CarpetaDatos.java`, `CandadoInstancia.java`, `InspectorBase.java`, `Traslado.java`, `Arranque.java`.
- `app/PuestaEnMarcha.java`, `app/MainApp.java`, `app/Vista.java` (RECUPERACION), `app/Contenedor.java`
  (`otraBaseAnterior`), `core/db/ConexionBD.java` (se quitó `rutaPredeterminada`), `core/db/Migraciones.java`
  (`versionMasReciente`).
- Pantallas: `vistas/login/recuperacion.fxml`, `modulos/login/RecuperacionController.java`, aviso en
  `administrador/secciones/InicioSeccion.java`.
- Pruebas: `core/datos/ArranqueTest.java` (23), `core/db/BaseAntigua.java`, `VistasTest.recuperacionAlArrancar` e
  `inicioAvisaSiHayOtraBaseAnterior`.

Capturas: `0-recuperacion`, `0b-recuperacion-confirmacion-1000x640`, `5b-jefe-inicio-otra-base`.
