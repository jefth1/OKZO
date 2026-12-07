# Alcance · 1.0.1 · G3a: permisos del cajero (datos, servicio y casillas del jefe)

Revisa el último commit de la rama («G3a: permisos del cajero»), con `git show HEAD`. Es la primera parte de G3
(`contexto/05-modulos.md`, sección «G3 · El cajero cuida los productos cuando el jefe no está», con su nota «Hecho
(G3a)»).

## Qué entra
- `V11__permisos_usuario.sql`: tabla y permisos por omisión para los cajeros que ya existían.
- `core/model/Permiso.java`, `core/dao/PermisoDAO(.SQLite).java`.
- `Permisos.exigir(Permiso)` y `deLaSesion()`.
- `UsuarioService`: `cambiarPermisos(id, vistos, nuevos)`, `permisosDeCajeros()`, `PermisosCambiados` y los
  permisos por omisión al dar de alta un cajero.
- Usuarios: columna «Permisos», botón «Permisos» y `PermisosDialogo`.
- Pruebas: `PermisosCajeroTest`, `MigracionesTest` (V10 → V11) y `VistasTest.elJefeEligeLosPermisosDeUnCajero`.
- Capturas: `17a-permisos-cajero` (el diálogo) y `17b-usuarios-permisos-guardados` (la lista tras guardar).

## Qué todavía no entra (G3b y G3c)
- Que los servicios de productos, inventario y proveedores **usen** `Permisos.exigir`; hoy siguen exigiendo al jefe.
- El panel del cajero, el atajo «Productos» en Caja y ocultar los costos.
- Las altas «Por aprobar».

Por eso, conceder un permiso todavía no le abre nada al cajero; G3 se entrega completo en la 1.0.1.

## Preguntas para los revisores
- ¿Las casillas y sus explicaciones son claras para el dueño de una tienda de abarrotes?
- ¿Falta algún caso de concurrencia o de seguridad en `cambiarPermisos` o en `exigir`?
