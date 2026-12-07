# Alcance · 1.0.1 · G2e (horario de alcohol confirmado)

Revisa **solo** esta subsección. El plan aprobado está en `contexto/05-modulos.md`, «Versión 1.0.1», punto G2.7;
lo implementado está en su nota «*Hecho (G2e)*».

Los cambios son el commit de G2e, que ya está en el historial: búscalo con `git log --oneline -5` (el que empieza
con «1.0.1 · G2e») y revisa con `git show <hash>`. La columna `regla_alcohol.confirmada` llegó antes, en V10
(commit de G2d).

- **Datos:**
  - `core/dao/ReglaAlcoholDAO(.SQLite)`: `horarioConfirmado()`. `guardarHorario` también confirma.
  - `core/service/ReglaAlcoholService`: `validar` rechaza el alcohol sin confirmar. Nuevos `SUGERIDO` y
    `validarHorario` (sacado de `TiendaService`).
  - `core/service/TiendaService`: `horarioAlcoholConfirmado()`. Guardar registra «confirmado» en la bitácora.
  - `core/service/ConfiguracionService`:
    - el constructor recibe `ReglaAlcoholDAO`;
    - `DatosConfiguracionInicial.horarioAlcohol`, con un constructor de 5 argumentos que usa el horario sugerido;
    - `completar` guarda el horario confirmado.
  - `core/util/Horas.java`, nuevo, sacado de `ConfiguracionSeccion.horaOpcional`.
- **Pantallas:**
  - `login/ConfiguracionInicialController` y `configuracion-inicial.fxml`: tarjeta «Venta de alcohol» con
    `alcoholDesde`, `alcoholHasta` y `mensajeAlcohol`, y su validación en `validarTarjetas`.
  - `administrador/secciones/ConfiguracionSeccion`: `confirmado` y `textoHorario`, con el estado en rojo y su
    mensaje.
  - `administrador/secciones/InicioSeccion`: `avisoAlcohol`, actualizado en `alMostrar`.
- **Pruebas:**
  - `BaseDatosPrueba` simula una tienda configurada, con el horario confirmado.
  - `ConfiguracionServiceTest.laConfiguracionInicialGuardaYConfirmaElHorarioDeAlcohol`.
  - `JefeAdministracionTest.sinConfirmarElHorarioCajaVendeTodoMenosAlcohol…`.
  - `MigracionesTest.unaTiendaQueActualizaDeV9…`, que comprueba `confirmada = 0`.
  - `VistasTest.elHorarioDeAlcoholSeConfirmaAlConfigurarYEnConfiguracion`.
- La suite completa pasa: 359 pruebas, 1 omitida.

Capturas: `16e-configuracion-inicial-alcohol`, `16f0-inicio-alcohol-sin-confirmar`,
`16f-configuracion-alcohol-sin-confirmar` y `16g-configuracion-alcohol-confirmado`.
