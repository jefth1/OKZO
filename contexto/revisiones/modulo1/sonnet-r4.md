VEREDICTO: CAMBIOS

Pruebas: `mvn -q clean test` NO pasa: 43 pruebas, 1 falla intermitente (`AuthServiceTest.dosVentanasALaVezNoPuedenBorrarUnBloqueo`, falló 2 de 3 veces) con `SQLITE_BUSY` tras 5 s. Las demás clases pasan.

## Hallazgos
1. [MEDIA] AuthServiceTest.java:155-157 — la "segunda ventana" recibe una `ConexionBD` nueva pero los DAO de la primera; dentro de su transacción los DAO abren otra conexión y chocan con el candado IMMEDIATE del mismo hilo (se bloquea sola). La prueba no verifica lo que dice y deja la suite en rojo de forma intermitente. La corrección de producción se lee bien.
   Sugerencia: segunda ventana completa con su propia `ConexionBD` y sus propios DAO.

## Choques con el resto del proyecto
Ninguno.

## Lo que está bien
`AuthService` decide todo en una transacción con `Decision`; guardia de `autorizarJefe`; PIN mal formado sin gastar intento; `wasNull` corregido; tienda nueva vs configurada; avisos de la configuración inicial visibles y probados.
