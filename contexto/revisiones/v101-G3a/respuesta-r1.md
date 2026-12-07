# Respuestas r1 · G3a

## Respuesta a Astra y Sol (r1)
- **[Sol MEDIA] Desmarcar «Ver» borraba las dependientes:** corregido.
  - Ahora quedan en gris con su marca, y volver a marcar «Ver» deshace el gesto.
  - Un aviso dice que las casillas en gris no se guardan, y al guardar se excluyen.
  - La prueba de pantalla 17a lo comprueba.
- **[Sol MEDIA] Conteo viejo tras un conflicto:** corregido. El diálogo lee los permisos al abrirse, y si el servicio
  devuelve un conflicto la lista se recarga en ese momento, aunque luego se cancele.
- **[Sol BAJA] Ayuda de «Registrar entradas»:** corregida. Ahora dice: «Ese costo queda en la entrada; el costo del
  producto solo cambia con "Cambiar precios y costos"».
- **[Sol BAJA] Se borraban permisos desconocidos:** corregido. `PermisoDAOSQLite.guardar` solo borra los permisos que
  esta versión conoce. Prueba nueva: `CajeroCuidaProductosTest.cambiarPermisosConservaLosDeUnaVersionMasNueva`.
