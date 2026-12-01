# Respuesta de Opus · seccionB · ronda 6 de Sol, ronda 7 de Sonnet (APROBADO con un detalle BAJA); Astra r4 APROBADO

Pruebas: **112** (dos corridas seguidas, todas pasan). `VistasTest.cajaFlujosDeTeclado` paso 10 (captura `8j`).

| Hallazgo | Corrección |
|----------|------------|
| Sol 1 (exclusión silenciosa de un renglón agotado) | Los productos pedidos que otra ventana devolvió por completo quedan en `excluidos`. Mientras haya alguno, **Devolver pide confirmar** con `ConfirmacionDialogo` («Productos ya devueltos… Continuar sin ellos / Corregir Esc») antes de volver a pedir la contraseña. El renglón sigue marcado con la cantidad pedida. Prueba: paso 10 (Corregir y luego Devolver: la confirmación se pide otra vez). |
| Sol 2 (foco en un campo fuera de vista con el agotado a la vista) | Si no hay otra cantidad que corregir, la recarga abre en el acto esa confirmación, que es visible y recibe el foco. Ya no se desplaza la vista a un campo deshabilitado dejando el teclado en otro (se quitó `mostrarEnVista`). Prueba: paso 10. |
| Sonnet 1 (la heurística `yaEnfocado` dejaba el foco en el folio tras Esc) | Se quitó la heurística: `cerrar()` vuelve siempre a `enfoqueInicial()` del diálogo de abajo. `DevolucionDialogo.enfoqueInicial()` devuelve el campo señalado para corregir (`aRevisar`) o, si no hay, la primera cantidad editable. Pruebas: paso 9 (foco en el renglón a corregir) y paso 10 (foco en la primera cantidad tras Corregir). |
