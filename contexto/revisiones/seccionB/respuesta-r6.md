# Respuesta de Opus · seccionB · ronda 5 de Sol (Sonnet r6 APROBADO con un detalle BAJA; Astra r4 APROBADO)

Pruebas: **112** (dos corridas seguidas, todas pasan). `VistasTest.cajaFlujosDeTeclado` paso 9 (captura `8i`):
devolución larga a 1000 × 640 con letra 20 y táctil. Mientras el jefe autoriza, otra ventana devuelve parte del último
producto. Tras la recarga, el foco queda en ese renglón (fuera de la vista inicial), lo capturado se conserva y la vista
baja hasta él (vvalue > 0.5) **después** de que corrió la restauración de foco encolada al cerrar la autorización.

| Hallazgo | Corrección |
|----------|------------|
| Sol 1 (renglón devuelto por completo en otra ventana) | `recargar` conserva la cantidad pedida también en el campo ya deshabilitado, lo marca (`.campo-a-revisar`: borde de error, sin desvanecerse, con la indicación «Ya devuelto por completo») y desplaza la vista hasta él (`Dialogo.mostrarEnVista`, porque no recibe foco). El mensaje nombra el producto y dice que no se incluirá. Además, la autorización del jefe lista los productos que sí van. |
| Sol 2 (la restauración de foco pisaba el renglón a corregir) | `Dialogo.cerrar()` recuerda el foco justo después de cerrar. Si antes del turno siguiente lo que vino después del cierre enfocó un control habilitado del cuerpo del diálogo de abajo, se respeta. Si no, vuelve a `enfoqueInicial()` como antes (la prueba del diálogo anidado sigue pasando). Probado en el paso 9. |
| Sonnet 1 (listener de foco sin retirar tras cerrar sesión) | La escena se guarda en un campo al mostrar y el listener se retira de esa escena al cerrar, aunque la raíz ya sea el login. |
