# Respuesta de Opus · seccionB · ronda 7 de Sol, ronda 8 de Sonnet (APROBADO con dos BAJA); Astra r4 APROBADO

Pruebas: **112** (dos corridas seguidas, todas pasan). `VistasTest.cajaFlujosDeTeclado` paso 10 ampliado.

| Hallazgo | Corrección |
|----------|------------|
| Sol 1 (exclusiones de cantidades en 0 y repetidas tras confirmar) | `excluidos` registra **id de renglón → nombre**, solo con cantidad pedida **positiva**. `confirmados` guarda las exclusiones aceptadas para el folio cargado (se vacía al cambiar de folio). Al confirmar, esos renglones se vacían y desmarcan, y una recarga posterior no vuelve a preguntar. Prueba: paso 10 (tras «Continuar sin ellos», el jefe cancela; Devolver va directo a la autorización). |
| Sol 2 («Continuar» cuando ya no queda nada) | Si de lo pedido no queda nada, la confirmación dice «Ya no queda nada que devolver» y ofrece **«Cerrar devolución»** o «Corregir». Prueba: paso 10 (con lo único pedido agotado; luego, al pedir otro producto, se ofrece «Continuar sin ellos»). |
| Sonnet 1 (`aRevisar` viejo tras corregir) | Se limpia en cuanto la solicitud pasa la validación, antes de pedir la autorización. |
| Sonnet 2 (`excluidos` no se vaciaba al recargar) | `recargar` empieza con `excluidos.clear()`. |
