VEREDICTO: CAMBIOS

## Hallazgos

1. [MEDIA] `AutorizacionDialogo.java:33`, `CajaController.java:306`, `CajaController.java:369`, `Dialogo.java:182` — Al abrir F8, Caja reemplaza la acción de cierre que limpia la contraseña. Si el jefe escribe y sale con Esc o «Cancelar», se cierra el diálogo sin vaciar el campo. Un fallo técnico durante la validación también deja el valor capturado en el diálogo abierto, porque la limpieza solo se ejecuta tras el éxito o un rechazo de negocio. `AutorizacionDialogo.java:38`, `ConexionBD.java:92`.  
   Por qué importa: La contraseña sigue en el control después de abandonar la autorización o después de que falle el intento.  
   Sugerencia: Dar al diálogo una limpieza propia que se ejecute aunque Caja registre su acción de cierre. Limpiar el campo en un `finally` alrededor de la validación de la contraseña.

2. [MEDIA] `CajaController.java:160`, `CajaController.java:174`, `CantidadDialogo.java:59` — Al escanear granel, Caja borra el código apenas abre la captura de peso. Si el cajero cancela, tiene que escanearlo otra vez. Si otra ventana cierra el turno mientras se captura el peso, el diálogo muestra «Abre la caja para empezar a vender», pero mantiene bloqueada Caja y no ofrece la apertura. `VentaService.java:77`, `CajaController.java:385`.  
   Por qué importa: Al salir del diálogo para abrir el turno, el cajero ya perdió el código que necesitaba para reintentar. La prueba de recuperación solo cubre un producto por pieza. `VistasTest.java:294`.  
   Sugerencia: Limpiar el código cuando el peso se haya aplicado. Si el turno se cierra durante la captura y el ticket está vacío, salir del diálogo de peso, ofrecer la apertura y conservar el código.

3. [MEDIA] `AperturaDialogo.java:36`, `AperturaDialogo.java:49`, `TurnoService.java:63` — Si otra ventana abre el turno mientras se muestra «Abrir caja», el servicio rechaza correctamente el segundo fondo con «La caja ya está abierta». El diálogo permanece bloqueando Caja y solo ofrece volver a intentar la apertura o cerrar sesión.  
   Por qué importa: El cajero tiene que salir y volver a entrar para usar un turno que ya está disponible.  
   Sugerencia: Distinguir el rechazo por turno ya abierto y ofrecer «Continuar en caja». Actualizar el estado del panel y devolver el foco al escaneo con el código conservado.

4. [MEDIA] `DevolucionDialogo.java:129`, `DevolucionDialogo.java:146`, `DevolucionService.java:124`, `DevolucionService.java:172` — Si otra ventana devuelve parte del mismo producto y deja menos cantidad disponible, el servicio rechaza la solicitud antes de comparar el importe. La pantalla solo recarga ante `ReembolsoDesactualizadoException`, así que conserva las cantidades disponibles anteriores.  
   Por qué importa: El mensaje indica un máximo y la tabla sigue mostrando otro. Volver a pulsar «Devolver» con la misma captura repite el rechazo.  
   Sugerencia: Recargar el folio también cuando cambie la cantidad disponible, tanto al calcular el reembolso como al guardarlo. Señalar la línea que requiere corrección antes de volver a pedir autorización.

## Choques con el resto del proyecto

El escaneo de granel borra el código antes de agregar el producto, en contra de `contexto/05-modulos.md:89`. La limpieza de la contraseña queda incompleta en los caminos descritos, frente a `contexto/04-ux-seguridad.md:24`.

## Lo que está bien

- El cierre normal de un diálogo retira los listeners de altura y foco. El aviso de cambio o devolución se conserva hasta que se agrega correctamente el primer renglón, también por F2. `Dialogo.java:200`, `CajaController.java:187`, `CajaController.java:233`.
- El servicio compara el importe que vio el jefe dentro de la transacción y antes de consumir la autorización. La prueba fuente comprueba que un importe distinto no guarda la devolución ni gasta la autorización. `DevolucionService.java:129`, `CajaReglasTest.java:492`.
- «Agregar pago» sigue limitado a agregar. La ayuda de Enter se actualiza con el método, el monto y el saldo, y el efectivo exacto conserva el flujo de un paso. `CobroDialogo.java:86`, `CobroDialogo.java:166`, `CobroDialogo.java:211`.

Revisión estática del código, las pruebas fuente y las capturas adjuntas. Maven quedó sin ejecutar.