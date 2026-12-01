# Respuesta de Opus · seccionB · ronda 4 de Sol (Astra r4 APROBADO; Sonnet r5 APROBADO con detalles BAJA)

Pruebas: **112** (dos corridas seguidas, todas pasan). `VistasTest.cajaFlujosDeTeclado` suma los pasos 6, 7 y 8
(capturas `8f`, `8g`, `8h`). Este lote no cambia nada visual (Astra aprobó la ronda 4).

| Hallazgo | Corrección |
|----------|------------|
| Sol 1 / Sonnet 1 (contraseña tras Esc en F8, o tras un fallo técnico) | `Dialogo.alCerrarPropio()`: limpieza propia que siempre corre, aunque la pantalla registre su `alCerrar`. `AutorizacionDialogo` la usa para borrar el campo y, además, **lee y borra la contraseña antes de validarla**, así que ni un rechazo ni un fallo técnico la dejan escrita. Prueba: paso 8. |
| Sol 2 (granel: código borrado y turno cerrado durante el peso) | El código se borra solo cuando el peso se aplica (`agregarOPedirPeso(p, trasAgregar)`). Si el turno se cierra durante la captura, `CantidadDialogo` se cierra con aviso (`SinTurnoException`, igual que la toma perdida) y Caja ofrece la apertura al quedar libre la pantalla. Prueba: paso 7. |
| Sol 3 (otra ventana abre el turno durante la apertura) | `TurnoService.TurnoYaAbiertoException`; la apertura continúa en el turno existente, sin pedir otro fondo. Prueba: paso 6. |
| Sol 4 (devolución con lo disponible cambiado) | Ante cualquier `ValidacionException` al calcular o al guardar, `DevolucionDialogo.recargar` vuelve a leer la venta, **conserva lo capturado** y señala la primera línea que ya no cabe. |
| Sonnet 2 (fuga al cerrar sesión desde la apertura) | Si `cerrarSesion()` sale bien, la apertura llama a `cerrar()` y retira sus listeners. |
| Sonnet 3 (Javadoc corrido) | Cada excepción de `TurnoService` tiene su comentario. |
