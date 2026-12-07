VEREDICTO: CAMBIOS

## Hallazgos

1. [MEDIA] `src/main/java/com/pos/modulos/administrador/dialogos/PermisosDialogo.java:76` — Desmarcar «Ver productos e inventario» borra las selecciones dependientes del formulario. Volver a marcarla habilita esas casillas, pero las deja desmarcadas. En el estado de la captura 17a, ese gesto dejaría fuera «Registrar entradas» y «Ajustar existencias» al guardar.  
   Por qué importa: El jefe puede creer que deshizo el cambio y terminar quitando permisos que quería conservar.  
   Sugerencia: Conserva las selecciones dependientes mientras se edita. Si «Ver productos e inventario» sigue desmarcada al guardar, exclúyelas y explica junto a la casilla qué permisos se quitarán.

2. [MEDIA] `src/main/java/com/pos/modulos/administrador/secciones/UsuariosSeccion.java:180` — Si hay un conflicto, el diálogo muestra los permisos vigentes, pero «Cancelar» deja en Usuarios el conteo anterior. Volver a abrir «Permisos» desde esa misma lista vuelve a mostrar las casillas antiguas.  
   Por qué importa: El jefe puede abrir el diálogo solo para consultar y salir creyendo que el cajero aún tiene un permiso que ya se revocó. El servicio protege el guardado, pero la pantalla solo descubre el conflicto al intentar guardar.  
   Sugerencia: Lee los permisos vigentes al abrir el diálogo y actualiza el conteo de la fila cuando el servicio devuelva un conflicto, incluso si el jefe decide cancelar.

3. [BAJA] `src/main/java/com/pos/core/model/Permiso.java:17` — La ayuda de «Registrar entradas» dice que el cajero captura el costo de la factura, pero no aclara cuándo ese dato cambia el costo del producto.  
   Por qué importa: En la captura 17a, Ana tiene «Registrar entradas» y «Cambiar precios y costos» está desmarcada. El jefe tiene que deducir si capturar el costo de una compra cambia el costo del catálogo.  
   Sugerencia: Indica que el costo de la factura queda en la entrada y que actualizar el costo del producto requiere «Cambiar precios y costos», como establece `contexto/05-modulos.md:595`.

4. [BAJA] `src/main/java/com/pos/core/dao/PermisoDAOSQLite.java:55` — Al cambiar una casilla conocida se borran también los permisos que esta versión ignora al leer. La prueba ya crea un registro `DEL_FUTURO` permitido por V11 en `src/test/java/com/pos/core/db/MigracionesTest.java:99`.  
   Por qué importa: El jefe puede borrar un permiso que nunca apareció en el diálogo. La tolerancia a nombres desconocidos solo cubre la lectura.  
   Sugerencia: Limita el reemplazo a los permisos conocidos y comprueba que `DEL_FUTURO` se conserva después de cambiar una casilla conocida.

## Choques con el resto del proyecto

Ninguno.

## Lo que está bien

- `src/main/java/com/pos/core/service/UsuarioService.java:81` valida al jefe y compara el conjunto visto con el vigente dentro de la misma transacción de escritura. El cambio y `CAMBIO_PERMISOS` se confirman juntos. `src/main/java/com/pos/core/service/Permisos.java:116` y `:168` comprueban que la cuenta esté activa y que la sesión siga vigente antes de consultar el permiso en la base.
- La captura 17a distingue las tareas básicas de Caja de los permisos delegados y explica quién aprueba las altas. La 17b confirma qué permisos quedaron y actualiza el conteo. Enter guarda desde las casillas, Esc cierra y el foco vuelve a la lista. `src/main/java/com/pos/modulos/administrador/dialogos/PermisosDialogo.java:39`, `src/main/java/com/pos/modulos/comun/Dialogo.java:110`, `src/main/java/com/pos/modulos/administrador/PanelAdministradorController.java:143`.
- Verificación estática del commit `15c8418`, sus pruebas y las dos capturas adjuntas.