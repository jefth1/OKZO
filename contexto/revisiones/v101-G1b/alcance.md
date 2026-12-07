# Alcance · 1.0.1 · G1b (respaldos)

Revisa **solo** lo de esta subsección. El plan aprobado está en `contexto/05-modulos.md`, «Versión 1.0.1», G1.4
(respaldos); las decisiones técnicas en «Decisiones técnicas (G1b · respaldos)». La restauración (G1.5, V9) es G1c y
aún **no** está; cerrar la ventana y `version_sesion` son G1d. G1a (arranque) ya fue aprobado: no lo revises salvo
donde G1b lo toca (`PuestaEnMarcha.abrir`).

Archivos (en `git diff` respecto al último commit):
- `core/service/RespaldoService.java` (nuevo): copia, verificación, publicación sin sobrescribir, rotación, antes de
  actualizar, tras el corte, manual, último respaldo, destino no privado.
- `core/model/Evento.java` (`RESPALDO`), `core/dao/BitacoraDAO.java` y `BitacoraDAOSQLite.java` (`ultimo(Evento)`),
  `core/db/ConexionBD.java` (`archivo()`), `app/Contenedor.java` (`respaldos()`, `inicializar(bd, carpeta)`),
  `app/PuestaEnMarcha.java` (respaldo antes de actualizar y aviso si falla).
- Caja: `modulos/trabajador/CajaController.java` y `vistas/trabajador/panel-trabajador.fxml` (respaldo tras el corte,
  aviso y «Reintentar respaldo»).
- Jefe: `modulos/administrador/secciones/ConfiguracionSeccion.java` (tarjeta Respaldos), `modulos/comun/Archivos.java`
  (elegir carpeta).
- Pruebas: `core/service/RespaldoServiceTest.java` (12), `core/db/BaseAntigua.enVersion`,
  `VistasTest.respaldoTrasCorteFallidoYReintento` y `jefeRespaldaDesdeConfiguracion`.

Capturas: `7d-caja-respaldo-fallido`, `7e-caja-respaldo-reintentado`, `10f-jefe-respaldos`.
