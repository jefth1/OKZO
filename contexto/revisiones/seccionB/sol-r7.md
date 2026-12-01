VEREDICTO: CAMBIOS

## Hallazgos

1. [MEDIA] `DevolucionDialogo.java:137`, `DevolucionDialogo.java:192`, `DevolucionDialogo.java:232` — La recarga agrega a «Productos ya devueltos» todo renglón agotado que tenga texto, incluso si el cajero escribió `0`. También vuelve a agregar renglones cuya exclusión el cajero ya confirmó, porque «Continuar sin ellos» vacía la lista pero conserva las cantidades de esos campos.  
   Por qué importa: La confirmación puede atribuirle al cajero una devolución que nunca solicitó. Si otro renglón cambia mientras el jefe revisa el reembolso, la siguiente recarga vuelve a pedir confirmación por una exclusión ya aceptada.  
   Sugerencia: Registrar las exclusiones por ID de renglón, a partir de las cantidades positivas del intento, y conservar cuáles se confirmaron mientras siga cargado el mismo folio.

2. [BAJA] `DevolucionDialogo.java:141`, `DevolucionDialogo.java:216`, `DevolucionDialogo.java:227` — Si se agotó el único renglón pedido, «Continuar sin ellos» anuncia que se pedirá autorización por el resto. Al pulsarlo, la pantalla vuelve a pedir que se capture una cantidad.  
   Por qué importa: El cajero recibe una acción que promete continuar cuando su solicitud ya quedó vacía. El paso 10 usa ese escenario y termina antes de pulsar «Continuar sin ellos». `VistasTest.java:429`, `VistasTest.java:475`.  
   Sugerencia: Si se agotaron todas las cantidades solicitadas, indicarlo y ofrecer volver a la lista para corregir o cerrar la devolución.

## Choques con el resto del proyecto

La confirmación debe identificar los productos efectivamente solicitados y explicar qué puede hacer el cajero con lo que queda. `contexto/05-modulos.md:93`, `contexto/04-ux-seguridad.md:20`.

## Lo que está bien

- La exclusión pendiente bloquea el pedido de autorización. «Corregir» devuelve el foco a una cantidad editable y conserva la confirmación pendiente. `DevolucionDialogo.java:112`, `DevolucionDialogo.java:246`, `Dialogo.java:230`, `VistasTest.java:471`.
- Si una cantidad aún es editable pero supera lo disponible, la recarga conserva el valor y devuelve el foco a ese campo. La pantalla entrega al servicio el importe revisado por el jefe, que se compara antes de consumir la autorización. `DevolucionDialogo.java:169`, `DevolucionDialogo.java:214`, `DevolucionService.java:129`, `VistasTest.java:411`.

Revisión estática del código y de las pruebas fuente, con las capturas `8i` y `8j` como referencia. Maven quedó sin ejecutar.