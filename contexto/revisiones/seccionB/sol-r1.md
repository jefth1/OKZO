VEREDICTO: CAMBIOS

## Hallazgos

1. [ALTA] `Dialogo.java:57`, `Dialogo.java:73`, `CajaController.java:66` y `CajaController.java:180` — La capa bloquea clics sobre el contenido de Caja, pero deja el campo de escaneo y los controles del diálogo inferior en el recorrido de Tab. El filtro de Caja omite los atajos mientras hay una capa, pero el Enter del campo de escaneo sigue activo si recupera el foco.  
   Por qué importa: El ticket puede cambiar mientras Cobro mantiene el total que capturó al abrir. El servicio cobra con el total vigente, por lo que el saldo o el cambio mostrado antes de confirmar puede diferir del resultado. `CobroDialogo.java:46`, `CobroDialogo.java:152`, `VentaService.java:270`.  
   Sugerencia: Confinar el foco y las acciones al diálogo superior. Conservar una salida explícita para la apertura obligatoria y verificar con Tab, Mayús+Tab y Enter sobre Cobro y una autorización anidada.

2. [ALTA] `Navegador.java:71`, `CajaController.java:368` — «Cerrar sesión» elimina el callback de pausa antes de ejecutarlo. Si SQLite falla al guardar, el primer intento conserva la sesión y muestra el error genérico. El segundo cierra la sesión sin volver a intentar la pausa. Además, Caja silencia todos los rechazos de negocio de la pausa, incluido un cambio de turno. `ConexionBD.java:93`, `MainApp.java:21`, `VentaService.java:214`, `VentaService.java:419`.  
   Por qué importa: Un ticket nuevo existe solo en memoria. Tras un fallo de guardado, seguir la indicación de «Intenta de nuevo» puede descartar la venta sin aviso.  
   Sugerencia: Mantener el callback hasta resolver la salida. Si la pausa falla, conservar el ticket y ofrecer un reintento. Si la toma ya se perdió, comunicar el estado y la ruta de recuperación que devuelve el servicio.

3. [MEDIA] `CobroDialogo.java:57`, `CobroDialogo.java:69`, `CobroDialogo.java:95` y `CobroDialogo.java:118` — Tarjeta y Transferencia quedan fuera del recorrido de teclado. A su vez, el monto y la referencia solo agregan un pago mediante Enter. «Finalizar venta» permanece deshabilitado hasta cubrir el saldo. En efectivo exacto, el primer Enter agrega el pago y el segundo guarda la venta. La captura `7b-caja-cobro` muestra que falta una acción visible para agregar el pago.  
   Por qué importa: El cobro combinado exige cambiar entre puntero y teclado. El cobro más frecuente requiere dos confirmaciones donde el proyecto pide una.  
   Sugerencia: Habilitar la selección de método por teclado y ofrecer «Agregar pago» para ratón y toque. Hacer que un solo Enter con efectivo exacto y monto vacío valide y finalice la venta.

4. [MEDIA] `CajaController.java:133`, `CajaController.java:152` y `CajaController.java:173` — Caja intenta seleccionar un renglón nuevo antes de cargarlo en la tabla. JavaFX ignora la selección de un índice que todavía está fuera de rango. En `7-caja-venta` sigue resaltada la leche, aunque el último escaneo de la prueba es la cerveza. `VistasTest.java:198`.  
   Por qué importa: F3 y Supr operan sobre la selección anterior. El cajero puede cambiar o quitar otro producto justo después de escanear. `CajaController.java:219`, `CajaController.java:325`.  
   Sugerencia: Actualizar la tabla antes de seleccionar y desplazar al índice devuelto por el servicio. Comprobar la selección al agregar un producto nuevo y al volver a escanear uno existente.

5. [MEDIA] `CajaController.java:90`, `CajaController.java:180` y `panel-trabajador.fxml:58` — La tabla queda fuera del recorrido de Tab y Caja carece de un atajo para elegir otro renglón desde el escaneo. «Ventas del día» y «Corte de caja» también quedan fuera de Tab y sin atajo. Supr es la única acción para quitar un renglón.  
   Por qué importa: Para corregir un renglón distinto del seleccionado o hacer el corte, un cajero que trabaja con teclado necesita usar el puntero. En modo táctil, quitar una línea exige una tecla.  
   Sugerencia: Permitir navegar los renglones con teclado y acceder a Ventas del día y Corte. Ofrecer una acción visible para quitar la línea seleccionada y devolver el foco al escaneo al terminar.

6. [MEDIA] `VentasDelDiaDialogo.java:18`, `VentasDelDiaDialogo.java:28` — Ventas del día muestra el resumen y solo ofrece «Cerrar». Falta abrir el detalle del folio. El servicio ya expone los renglones, los pagos y el cambio. `DevolucionService.java:52`, `Caja.java:144`.  
   Por qué importa: El cajero puede ver que una venta tuvo varios métodos de pago, pero no cuánto se registró en cada uno ni cuánto cambio se entregó.  
   Sugerencia: Abrir un detalle de solo lectura desde la fila seleccionada, accesible por teclado y toque.

7. [MEDIA] `DevolucionDialogo.java:41`, `DevolucionDialogo.java:74`, `Dialogo.java:54` — La devolución agrega un campo por renglón a una cuadrícula sin desplazamiento. El diálogo tampoco ofrece un área desplazable.  
   Por qué importa: Un ticket con suficientes renglones rebasa el alto disponible. Con letra de 20 px y densidad táctil, esto ocurre con menos renglones y puede dejar campos o acciones fuera del área visible.  
   Sugerencia: Hacer desplazable la lista de productos y mantener visibles las acciones de devolución. Verificar el recorrido por teclado con un ticket largo a 1000 × 640.

8. [MEDIA] `DevolucionDialogo.java:97`, `DevolucionDialogo.java:117` — Caja abre la autorización del jefe aunque la cantidad capturada supere la disponible en la venta que acaba de cargar. El rechazo llega después de pedir la contraseña, cuando el servicio valida el máximo. `DevolucionService.java:83`, `DevolucionService.java:124`.  
   Por qué importa: Un error de captura que Caja ya puede detectar interrumpe al jefe y obliga a pedir la contraseña de nuevo tras corregirlo.  
   Sugerencia: Comparar cada cantidad con el disponible mostrado y enfocar el campo inválido antes de abrir la autorización. Conservar la validación transaccional del servicio.

9. [MEDIA] `CorteDialogo.java:31`, `CorteDialogo.java:83` — Enter en «Efectivo contado en caja» ejecuta el cierre directamente. La vista muestra la diferencia mientras se escribe, pero omite un paso de confirmación que explique que se cerrará el turno con esas cifras.  
   Por qué importa: El Enter que el cajero usa para terminar de capturar puede guardar un corte con una cifra equivocada. El servicio registra el contado y la diferencia en ese momento. `TurnoService.java:115`.  
   Sugerencia: Pedir una confirmación explícita con el contado, la diferencia y la consecuencia de cerrar el turno. Si se actualiza el resumen, volver a pedir la confirmación con las nuevas cifras.

10. [MEDIA] `CantidadDialogo.java:42`, `Dialogo.java:113`, `CajaController.java:159` y `CajaController.java:219` — El diálogo cierra en cuanto la cantidad tiene un formato válido. Los límites y el importe se comprueban después, desde Caja. Al escanear granel, el código también se limpia antes de pedir el peso.  
    Por qué importa: Un peso de `0.000` tiene formato válido, pero el servicio lo rechaza. Para corregirlo, el cajero debe escanear de nuevo. En F3, debe volver a abrir el diálogo y recapturar el dato. `Unidad.java:44`, `Ticket.java:169`.  
    Sugerencia: Mantener el diálogo y el valor capturado cuando el servicio devuelve un error corregible. Cerrar al aplicar el cambio o al recibir un rechazo definitivo, como la pérdida de la toma.

## Choques con el resto del proyecto

La pausa automática al salir debe conservar el ticket para el siguiente cajero. La pantalla debe permitir consultar el detalle de la venta y cumplir los recorridos de teclado, el Enter único para efectivo exacto y la confirmación del cierre de turno. `contexto/05-modulos.md:17`, `contexto/05-modulos.md:72`, `contexto/04-ux-seguridad.md:4`.

## Lo que está bien

- Cancelar la venta actual, cancelar una pausada y devolver solicitan autorizaciones distintas. La contraseña pasa por `AuthService`, con bloqueo compartido, y el servicio de negocio consume la autorización y registra quién autorizó. `AutorizacionDialogo.java:36`, `AuthService.java:105`, `VentaService.java:224`, `VentaService.java:242`, `DevolucionService.java:93`.
- Cobro usa el cálculo de saldo y cambio del servicio. La escritura vuelve a comprobar alcohol y guarda folio, pagos y movimientos juntos. Corte envía el turno y el efectivo esperado que se mostraron al cajero. `CobroDialogo.java:118`, `VentaService.java:281`, `CorteDialogo.java:93`.
- Cambiar el folio o iniciar otra búsqueda limpia las líneas de la devolución anterior. Si Cobro detecta la pérdida de la toma, cierra y pasa el aviso a Caja. `DevolucionDialogo.java:35`, `DevolucionDialogo.java:53`, `CobroDialogo.java:161`.

Revisión estática del código, las pruebas fuente y las capturas adjuntas. La suite de Maven quedó sin ejecutar.