VEREDICTO: CAMBIOS

Pruebas: `mvn -q clean test` 105 pruebas sin fallos. Hallazgos 1 y 2 comprobados con una prueba aparte con ventana real.

## Hallazgos
1. [ALTA] PausadasDialogo/DevolucionDialogo — al cerrar la autorización anidada (Esc o error) el foco salta a "Apariencia"; el diálogo de abajo queda sin teclado y las teclas F bloqueadas.
2. [ALTA] CajaController/Dialogo — la apertura de caja se cierra con Esc y no hay forma de reabrirla (callejón sin salida).
3. [MEDIA] CorteDialogo — si `cargar()` falló, `resumen` es null y "Cerrar turno" lanza NullPointerException.
4. [MEDIA] DevolucionDialogo — una búsqueda fallida no limpia la venta anterior; la autorización y la devolución pueden aplicarse a otro folio.
5. [BAJA] CajaController.reanudar — si reanudar falla después de pausar la actual, no se avisa dónde quedó la venta.
6. [BAJA] CobroDialogo — con TomaPerdidaException el diálogo sigue abierto con la venta anterior.

## Choques con el resto del proyecto
Ninguno. Los servicios se usan correctamente.

## Lo que está bien
Cantidades y montos sin double; atajos desactivados con diálogo abierto; foco al escaneo al cerrar; Supr seguro; `Navegador.alSalir` sin acumulación; la capa oscura bloquea clics.
