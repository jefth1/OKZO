# Alcance · 1.0.1 · G1c (restaurar un respaldo)

Revisa **solo** lo de esta subsección. El plan aprobado está en `contexto/05-modulos.md`, «Versión 1.0.1», G1.5
(restauración); las decisiones técnicas en «Decisiones técnicas (G1c · restauración)» (al final del archivo). G1a
(arranque) y G1b (respaldos) ya fueron aprobados: no los revises salvo donde G1c los toca (`Arranque.preparar`,
`PuestaEnMarcha`, `RespaldoService.antesDeRestaurar` y `disponibles`, la tarjeta Respaldos de Configuración). Cerrar la
ventana y `version_sesion` son G1d; nada de G2/G3 está todavía.

Cambios: **`git diff 8d6901d`** (el commit `dec88b8` es un WIP con el núcleo; el resto está sin commit en el árbol).

- Base: `db/migraciones/V9__tienda_identificador_folios.sql`, `core/db/Migraciones.java`,
  `core/dao/VentaDAOSQLite.siguienteFolio` (folio mínimo).
- Núcleo: `core/service/RestauracionService.java` (nuevo: preparar, verificar, resumen, confirmar como jefe en sesión o
  con un jefe de la copia, tienda, folios), `core/datos/Restauracion.java` (nuevo: dejar pendiente e instalar al
  arrancar), `core/datos/Arranque.java`, `app/PuestaEnMarcha.java`, `core/service/RespaldoService.java`
  (`ANTES_DE_RESTAURAR`, `antesDeRestaurar`, `disponibles`), `core/model/Evento.java` (`RESTAURACION`),
  `core/datos/Traslado.java`, `app/Contenedor.java`.
- Pantalla: `vistas/login/restaurar-respaldo.fxml` y `modulos/login/RestaurarRespaldoController.java` (nuevos),
  `app/Vista.java`, `modulos/comun/Archivos.java` (elegir archivo `.db`).
- Entradas: `vistas/login/recuperacion.fxml` + `RecuperacionController`, `vistas/login/configuracion-inicial.fxml` +
  `ConfiguracionInicialController`, `modulos/administrador/secciones/ConfiguracionSeccion.java` (tarjeta Respaldos), y el
  aviso de una vez en `LoginController`.
- Pruebas: `core/service/RestauracionServiceTest.java` (12), `core/db/MigracionesTest.java` (V9),
  `VistasTest.jefeRestauraUnRespaldo`.

Capturas: `10g-restaurar-eleccion`, `10h-restaurar-confirmacion-1000x640`, `10i-restaurar-listo`, `0-recuperacion`,
`1-configuracion-inicial`, `10f-jefe-respaldos`.
