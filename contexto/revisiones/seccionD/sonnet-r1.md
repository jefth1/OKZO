VEREDICTO: APROBADO

`mvn -q clean test` código 0, sin fallos. No modificó archivos.

## Hallazgos
1. [BAJA] `cambiarPin`/`cambiarContrasena` aceptan usuarios desactivados. Inocuo (el jefe puede preparar el secreto
   antes de reactivar). Sugerencia: dejarlo o documentarlo. → Documentado en `contexto/05-modulos.md`.
2. [BAJA] `buscarPorNombre`/`existeNombre` cargan la tabla y comparan en Java. Aceptable para una tienda pequeña; la
   UNIQUE NOCASE queda de respaldo en ASCII.
3. [BAJA] PIN y contraseña pasan por `String` hasta el recolector; los `PasswordField` se limpian en `alCerrarPropio`.
   Limitación conocida de JavaFX; sin fuga a pantalla, bitácora ni mensajes.

## Choques con el resto del proyecto
Ninguno (proveedores compartidos con la sección C, eventos sin CHECK, misma regla de alcohol que Caja).

## Lo que está bien
Regla del último jefe y de uno mismo dentro de la transacción IMMEDIATE; todos los métodos exigen jefe; validación
en el servicio; SQL parametrizado; UPSERT válidos; bitácora en la misma transacción; pruebas pasan.
