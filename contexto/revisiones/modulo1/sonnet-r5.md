VEREDICTO: APROBADO

Pruebas: `mvn -q clean test` dos veces seguidas: 44 pruebas, 0 fallos, 0 errores. `AuthServiceTest` 6 veces por separado, sin `SQLITE_BUSY`.

## Hallazgos
1. [BAJA] AuthServiceTest — falta una prueba directa del camino `NO_DISPONIBLE` de `autenticar`. La lógica es correcta; el caso real (desactivar) llega en la sección D: probarlo entonces.

## Choques con el resto del proyecto
Ninguno.

## Lo que está bien
Prueba de concurrencia bien armada (dos conexiones con sus DAO, errores propagados, bloqueo vigente verificado). `autenticar` relee al usuario dentro de la transacción. Salida «Ir al inicio de sesión» con una sola acción primaria, probada con ventana real.
