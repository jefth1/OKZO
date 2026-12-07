VEREDICTO: CAMBIOS

## Hallazgos

1. [ALTA] `RespaldoService.java:538`, `RespaldoService.java:543`, `RespaldoService.java:545` — La reserva exclusiva protege el nombre al crearlo. El movimiento posterior usa `REPLACE_EXISTING` y puede sobrescribir el archivo que ocupe ese nombre si la reserva cambió entretanto en una carpeta compartida.  
   Por qué importa: G1.4 garantiza que OKZO nunca sobrescribe un archivo en el destino elegido.  
   Sugerencia: Usar una operación que garantice publicación sin reemplazo. Si el destino carece de esa garantía, explicar el motivo y ofrecer «Respaldar ahora» en la carpeta de OKZO.

2. [ALTA] `RespaldoService.java:428`, `RespaldoService.java:440`, `RespaldoService.java:449`, `RespaldoService.java:564` — Si falla la sincronización de la carpeta y también falla el borrado, el archivo conserva su nombre final. `listar()` lo acepta por su nombre y tamaño, aunque la operación devolvió un error.  
   Por qué importa: El intento fallido puede ocultar el aviso de Caja y ocupar uno de los 30 lugares de la rotación, desplazando una copia confirmada.  
   Sugerencia: Exigir constancia de publicación confirmada para aceptar una copia nueva en la lista, el estado del corte y la rotación. Cubrir en una prueba el fallo de sincronización seguido de un fallo de borrado.

3. [MEDIA] `RespaldoService.java:228`, `RespaldoService.java:237`, `RespaldoService.java:419`, `V2__seguridad.sql:17` — Caja acepta un archivo con la misma fecha y hora que el corte, aunque la copia sea anterior dentro de ese segundo. También acepta un evento `RESPALDO` registrado después del corte sin comprobar que la copia lo contenga.  
   Por qué importa: Si falla la copia del último corte, Caja puede ocultar «Reintentar respaldo» al cajero actual y al siguiente. La prueba de `RespaldoServiceTest.java:267` parte sin respaldos previos y no cubre ese caso.  
   Sugerencia: Vincular la confirmación al identificador del corte incluido en la copia verificada y mantener el aviso hasta que una copia confirmada cubra ese corte.

4. [MEDIA] `ConfiguracionSeccion.java:195`, `ConfiguracionSeccion.java:240`, `ConfiguracionSeccion.java:264`, `PanelAdministradorController.java:111` — Si el jefe cambia de sección mientras se guarda la copia, el resultado se escribe en la vista fuera de pantalla. Al volver, `alMostrar()` lo borra porque el trabajo ya terminó.  
   Por qué importa: El jefe puede perder el aviso de que el archivo quedó guardado pero faltó registrar el final en la bitácora.  
   Sugerencia: Conservar el resultado hasta que se muestre en Configuración, usando el patrón de resultados pendientes de `VistaSeccion.java:132`.

## Choques con el resto del proyecto

La publicación con reemplazo en el destino alternativo contradice la garantía de G1.4 (`contexto/05-modulos.md:394`). La pérdida del resultado al volver a Configuración rompe el patrón de resultados en segundo plano que ya usa el panel del jefe (`contexto/05-modulos.md:293`, `VistaSeccion.java:136`).

## Lo que está bien

El arranque se detiene si la inspección previa falla (`RespaldoService.java:179`, `PuestaEnMarcha.java:132`). El respaldo manual registra el inicio antes de copiar y revalida la sesión y el rol al publicar (`RespaldoService.java:267`, `RespaldoService.java:276`). Las capturas 7d y 7f muestran el reintento bajo el escaneo, con un botón que admite foco de teclado (`panel-trabajador.fxml:41`). La 7e muestra el resultado del reintento correcto y la 10f, la fecha y ubicación del último respaldo.

Verificación estática del código y las capturas.