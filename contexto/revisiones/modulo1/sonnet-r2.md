VEREDICTO: CAMBIOS

Pruebas: `mvn -q clean test` pasó completo, sin fallos (37 pruebas).

## Hallazgos
1. [MEDIA] src/main/java/com/pos/core/util/Dinero.java:31-35 — `aCentavos` convierte "12,50" en $1,250.00, un error de 100 veces en silencio. Quita todas las comas antes de validar; "1,2,3" también pasa como 123. `longValueExact()` lanza `ArithmeticException` con montos enormes.
   Sugerencia: aceptar la coma solo como separador de miles bien formado y convertir el desbordamiento en `IllegalArgumentException`; probar "12,50", "1,2,3", "1,23".
2. [BAJA] AuthService.java:112-122 — el bloqueo y su registro en bitácora no son atómicos (regla 7 dice "misma transacción").
3. [BAJA] AuthService.java:90-94 — `autorizarJefe` suma un fallo a todos los jefes: un cajero puede bloquear el login del jefe 30 s. Aceptable; documentar o registrar la autorización fallida.
4. [BAJA] MigracionesTest — falta probar la actualización de V1 a V2 con datos existentes.
5. [BAJA] V2__seguridad.sql — `bitacora.fecha` usa `CURRENT_TIMESTAMP` (UTC); los reportes por día serán en hora local. Decidir y documentar antes de crear ventas.

## Choques con el resto del proyecto
Ninguno.

## Lo que está bien
Todas las correcciones de la ronda 1 verificadas: bloqueo persistente, IMMEDIATE + espera, mensajes genéricos, configuración inicial transaccional, permisos releídos de la BD, 72 bytes, panel conservado, Cancelar/Esc, flechas del teclado, aviso de cajero sin agregar, lectura tolerante de apariencia, BigDecimal HALF_UP.
