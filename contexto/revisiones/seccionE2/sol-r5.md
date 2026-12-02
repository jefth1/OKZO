VEREDICTO: CAMBIOS

## Hallazgos

1. [ALTA] `LibroExcel.java:249` y `LibroExcel.java:255` — Si falla la copia, se borra lo que esté en la ruta de destino en ese momento. `CREATE_NEW` garantiza que el nombre estaba libre al abrirlo, pero el borrado posterior no comprueba que siga apuntando al archivo creado por OKZO.

   Por qué importa: En una carpeta compartida, si otro proceso sustituye el archivo durante una copia que luego falla, la limpieza puede borrar el libro de ese proceso.

   Sugerencia: Usar una operación que publique el temporal completo sin reemplazar. Si el destino no ofrece esa garantía, pedir al jefe que elija otra carpeta.

2. [MEDIA] `LibroExcel.java:249`, `LibroExcel.java:251` y `SegundoPlano.java:53` — En destinos sin enlaces duros, el `.xlsx` aparece con su nombre definitivo antes de que termine la copia. Si se cierra la aplicación durante ese paso, el hilo de exportación puede terminar sin ejecutar la limpieza.

   Por qué importa: Puede quedar un libro incompleto con apariencia de archivo final y solo el registro «Iniciada» en la bitácora (`ExcelService.java:259`, `ExcelService.java:274`).

   Sugerencia: Mantener el libro bajo un nombre temporal hasta poder publicarlo completo sin reemplazar.

3. [MEDIA] `Navegador.java:83`, `Sesion.java:49`, `Sesion.java:69` y `ExcelService.java:299` — El hallazgo 4 sigue abierto. Los reintentos y el cambio de permisos salieron del bloqueo, pero «Cerrar sesión» todavía espera en el hilo de JavaFX mientras el intento hace operaciones de disco. En destinos sin enlaces, la espera abarca toda la copia (`LibroExcel.java:249`).

   Por qué importa: Durante una demora del disco, la ventana deja de responder y el jefe no recibe indicación de que el cierre está en curso.

   Sugerencia: Coordinar la espera fuera de JavaFX y mostrar «Cerrando sesión…» mientras se resuelve la publicación, conservando la comprobación de sesión.

4. [MEDIA] `VistaSeccion.java:51`, `VistaSeccion.java:135` y `VistaSeccion.java:151` — El hallazgo 5 quedó corregido en parte. Si ya hay un resultado pendiente y se ejecuta el callback de otra exportación después de restaurar la sección, pero antes de `mostrarPendientes()`, el callback escribe su resultado en la etiqueta y `mostrarPendientes()` lo sustituye por el anterior.

   Por qué importa: El jefe puede perder la ruta del segundo libro o el aviso de que quedó pendiente el cierre en la bitácora.

   Sugerencia: Pasar ambas llegadas por la misma cola y conservar el lote hasta que se muestre completo con la sección visible.

## Choques con el resto del proyecto

- La copia al nombre definitivo antes de terminar contradice la publicación en un solo paso descrita en `contexto/05-modulos.md:275`. La carrera de avisos incumple la recuperación de todos los resultados al volver a la sección (`contexto/05-modulos.md:290`).

## Lo que está bien

- El selector ya entrega el destino sin permiso de reemplazo. Tanto el enlace duro como `CREATE_NEW` rechazan un nombre ocupado al crearlo, y la exportación prueba el siguiente sufijo (`Archivos.java:41`, `LibroExcel.java:241`, `LibroExcel.java:249`, `ExcelService.java:312`).
- El formato se aplica al valor numérico guardado y conserva `00123` en el resultado de una fórmula y `00000` en una celda numérica con valor cero (`ImportacionService.java:519`, `JefeExcelTest.java:490`).
- La sección acumula los avisos que llegan mientras está fuera de escena y activa su recuperación también al regresar de Apariencia (`VistaSeccion.java:51`, `VistaSeccion.java:138`, `Navegador.java:111`).

Revisión estática del commit `9bd4176`, sin ejecutar pruebas.