VEREDICTO: CAMBIOS

## Hallazgos

1. [ALTA] `core/datos/Restauracion.java:94`, `:100`, `:105`, `:268` y `app/PuestaEnMarcha.java:43` — El hallazgo 4 de la ronda 3 sigue abierto. Con `-Dokzo.db`, `caja` y `caja.db` son rutas con candados distintos, pero al quitar `.db` ambas comparten la marca y la copia pendiente. El instalador verifica la huella de la copia sin comprobar a qué base se autorizó restaurarla. La prueba de `RestauracionServiceTest.java:517` usa `prueba.db` y `vecina.db`, que generan nombres distintos.

   Por qué importa: al abrir `caja`, OKZO puede instalar el respaldo autorizado para `caja.db` y sustituir los datos de otra tienda sin autorización de su jefe.

   Sugerencia: vincular la marca a la ruta de destino y comprobarla antes de instalar. Derivar los nombres auxiliares del nombre completo de la base y agregar una prueba con `caja` y `caja.db`.

2. [ALTA] `core/datos/Restauracion.java:100`, `:247`, `:249`, `:528` y `:534` — La limpieza de arranque puede borrar otra base de la misma carpeta. Al abrir `caja.db`, si falta la marca, se borra `caja-restauracion-pendiente.db` aunque sea una base independiente. El patrón de temporales también incluye archivos como `.caja-restauracion-historico.db`, aunque el servicio crea temporales con UUID y extensión `.tmp` (`core/service/RestauracionService.java:183`).

   Por qué importa: abrir OKZO puede borrar una base vecina sin que nadie haya iniciado una restauración.

   Sugerencia: guardar los archivos de restauración en un directorio privado por base, en el mismo sistema de archivos. Limitar la limpieza a los nombres que genera el servicio dentro de ese directorio y probar que las bases vecinas se conservan.

## Choques con el resto del proyecto

La instalación en otra base elude el rechazo de respaldos de otra tienda. La limpieza tampoco respeta el aislamiento de copias y temporales entre bases de la misma carpeta. `contexto/05-modulos.md:414`, `:649` y `:656`.

## Lo que está bien

En Linux, el canal de lectura y la conexión se cierran después del reemplazo. Una sola inspección decide si se aplaza, y `-journal` se conserva con la base dañada y se aparta de la ruta activa. `core/datos/Restauracion.java:275`, `:341`, `:416` y `:548`.

Configuración inicial muestra el resultado junto a «Restaurar un respaldo…». El paso final dice que hay que cerrar y volver a abrir OKZO, tal como se ve en `10i-restaurar-listo.png`. `ConfiguracionInicialController.java:51`, `configuracion-inicial.fxml:44` y `restaurar-respaldo.fxml:82`.

Revisión estática del código y la captura. Los informes existentes de Surefire registran 24 pruebas de restauración y 22 de vistas sin fallos. No ejecuté Maven ni modifiqué archivos.