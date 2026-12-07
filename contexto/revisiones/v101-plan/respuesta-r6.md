# Respuesta de Opus · Plan 1.0.1 · ronda 6

1. Marca de instalación limpia → se crea en una sola transacción con `traslado` y `version_esquema` en 8, sin tablas de
   operación: la 1.0.0 no migra y falla antes del asistente. Igual al marcar una base sin jefe de un portable. Prueba
   con el portable: falla antes del asistente y no aparecen tablas de operación.
2. `datos/` recién creada → también se sincroniza `~/.okzo` antes de la marca; incluido en las pruebas de interrupción.
3. Repetir el traslado solo con evidencia → solo si hay marca + `traslado-en-curso` + tablas `_trasladada` con datos.
   Sin esa evidencia, si falta `datos/okzo.db`, OKZO nunca crea una tienda vacía ni vuelve sola a la base vieja: abre la
   recuperación autenticada con los respaldos listados y conserva los archivos; empezar de cero exige escribir
   «EMPEZAR DE CERO».
