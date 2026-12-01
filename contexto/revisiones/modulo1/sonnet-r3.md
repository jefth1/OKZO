VEREDICTO: CAMBIOS

Pruebas: `mvn -q clean test` pasó completo (40 pruebas).

## Hallazgos
1. [MEDIA] ConfiguracionInicialController.java:100-102 y :151 — los errores que devuelve el servicio al terminar quedan en una etiqueta oculta. `validarTarjetas()` oculta `mensaje` y el `catch` solo hace `setText`. Ejemplo: un cajero con el mismo nombre que el jefe → "El nombre … está repetido." invisible; "Terminar configuración" parece no hacer nada.
   Sugerencia: `Controles.mostrarMensaje(mensaje, e.getMessage())` en el catch; validar en el controlador cajero vs jefe y señalarlo en `mensajeCajero`; prueba de vista que lo verifique.
2. [BAJA] Permisos/UsuarioService dependen de `Sesion` (estática, sin sincronización). Correcto para el hilo de JavaFX; documentarlo o usar `volatile`.
3. [BAJA] AuthService: el acceso correcto reinicia el contador fuera de transacción. Inofensivo; no requiere cambio.

## Choques con el resto del proyecto
Ninguno. Regla 7 de `02-arquitectura.md` coincide con el código; la base real sigue en V1, así que ajustar V2 antes de publicarse es válido.

## Lo que está bien
Transacciones de fallos y bitácora, `coincide` sin límite al verificar, `Dinero.aCentavos` estricto, `aplicarHasta` + prueba V1→V2, `Paleta.contorno` + ContrasteTest, recorte de miniaturas, señalamiento por tarjeta.
