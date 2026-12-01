VEREDICTO: CAMBIOS

## Hallazgos

1. [ALTA] `Dialogo.java:123`, `Dialogo.java:182`, `AutorizacionDialogo.java:39` — Cada diálogo registra un listener de altura que lo conserva referenciado desde las capas de Caja. Al cerrar se quita el listener de foco, pero el de altura sigue registrado. El campo de contraseña se limpia únicamente cuando falla la validación.  
   Por qué importa: Tras una autorización exitosa o al salir con Esc después de escribir, la contraseña queda en texto claro en un campo oculto que sigue en memoria mientras Caja permanece abierta.  
   Sugerencia: Retirar el listener de altura al cerrar y limpiar `PasswordField` en todos los caminos de salida, incluida la autorización exitosa.

2. [MEDIA] `DevolucionDialogo.java:129`, `DevolucionDialogo.java:138`, `DevolucionService.java:100`, `DevolucionService.java:154` — La pantalla muestra un importe al jefe, pero la confirmación solo envía el folio, las cantidades y la autorización. El servicio vuelve a calcular el importe y guarda el resultado aunque difiera del mostrado.  
   Por qué importa: Si otra ventana registra una devolución parcial del mismo granel mientras está abierta la autorización, la cantidad elegida puede seguir disponible y el redondeo acumulado puede cambiar el efectivo que finalmente se registra.  
   Sugerencia: Enviar el importe revisado y compararlo con el importe recalculado dentro de la transacción, antes de consumir la autorización. Si cambió, mostrar las cifras actualizadas y pedir autorización de nuevo, como hace el corte con el efectivo esperado. `TurnoService.java:111`.

3. [MEDIA] `CajaController.java:159`, `CajaController.java:183`, `CajaController.java:225` — El aviso anterior se borra al pulsar Enter en el escaneo con el ticket vacío. F2 agrega por otra ruta que conserva el aviso, y un código desconocido lo borra antes de agregar ningún producto.  
   Por qué importa: La orden de entregar el reembolso o el cambio puede quedar junto a la venta del siguiente cliente si esta empieza con F2. Un escaneo fallido también puede quitar la cifra antes de que el cajero termine de consultarla.  
   Sugerencia: Borrar el aviso cuando se agregue correctamente el primer renglón del siguiente ticket, en el método común de escaneo, búsqueda y captura de peso.

4. [MEDIA] `CajaController.java:78`, `CajaController.java:164`, `CajaController.java:322`, `TurnoService.java:56` — Si otra ventana cierra el turno cuando esta Caja tiene el ticket vacío, el siguiente escaneo recibe «Abre la caja para empezar a vender». La apertura solo se muestra al cargar el panel o después de un corte desde ese mismo panel.  
   Por qué importa: El mensaje pide una acción que la pantalla actual no ofrece. El cajero tiene que deducir que debe cerrar sesión y volver a entrar para abrir el turno.  
   Sugerencia: Cuando Caja detecte que ya no hay turno abierto y el ticket esté vacío, ofrecer la apertura desde el panel y conservar el código capturado para reintentar.

## Choques con el resto del proyecto

La contraseña retenida contradice `contexto/04-ux-seguridad.md:23`. La devolución puede guardar un importe distinto del revisado por el jefe y su aviso no sigue el inicio efectivo de la siguiente venta, ambos comportamientos definidos en `contexto/05-modulos.md:80`.

## Lo que está bien

- «Agregar pago» solo actualiza la lista y se deshabilita al cubrir el total. El Enter de efectivo exacto conserva el flujo de un paso. `CobroDialogo.java:75`, `CobroDialogo.java:160`, `CobroDialogo.java:193`.
- La apertura bloquea la barra superior y ofrece su propio «Cerrar sesión». Si falla la pausa de la venta en curso, el navegador conserva la sesión y vuelve a intentar la pausa en la siguiente salida. `CajaController.java:355`, `AperturaDialogo.java:25`, `Navegador.java:75`.
- El corte pide confirmar contado, esperado y diferencia. La devolución valida las cantidades antes de pedir la contraseña y muestra el folio en el aviso final. `CorteDialogo.java:99`, `DevolucionDialogo.java:112`, `DevolucionDialogo.java:157`.

Revisión estática del código, las pruebas fuente y las capturas adjuntas. Maven quedó sin ejecutar.