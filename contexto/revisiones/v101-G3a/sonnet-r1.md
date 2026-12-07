# Sonnet · G3a · ronda 1 (código, commit 15c8418)

Revisé de solo lectura: V11, `PermisoDAOSQLite`, `Permisos.exigir` y `deLaSesion`, `UsuarioService.cambiarPermisos`,
los permisos por omisión, `PermisosDialogo`, `UsuariosSeccion` y las pruebas.

## Verificado sin problema
- **V11:** ninguna línea de comentario lleva `;` (comprobado con grep). La tabla usa clave compuesta, `ON DELETE
  CASCADE` y sin CHECK sobre el nombre, a propósito. El `INSERT ... SELECT` con producto cartesiano da una fila por
  cajero y permiso, y filtra `rol = 'TRABAJADOR'` (el nombre del enum `Rol`). `MigracionesTest` lo prueba de V10 a V11,
  incluido un permiso desconocido.
- **`PermisoDAOSQLite`:** `valueOf` falla de forma controlada con nombres desconocidos o nulos y no impide leer los
  demás. `guardar` hace DELETE más INSERT por lote en la conexión de la transacción actual. Con un conjunto vacío el
  lote queda vacío y no hace nada.
- **`Permisos`:** `exigir` pasa por `exigirUsuario()` (sesión vigente y usuario activo), el jefe pasa siempre y el
  cajero se lee de la base en cada llamada, así que quitar un permiso vale al instante. El constructor de un argumento
  es de paquete y solo lo usa `AuthService`, que nunca pide permisos de cajero. Si alguien lo hiciera, falla con
  `IllegalStateException` y no concede nada. `deLaSesion` devuelve vacío sin sesión.
- **`cambiarPermisos`:**
  - Todo ocurre en una sola `enTransaccion` con `BEGIN IMMEDIATE`: exige jefe, busca al usuario, lo rechaza si es jefe,
    compara `actuales` con `vistos` y guarda más bitácora, o nada.
  - La detección de otro jefe es correcta: `Set.equals` entre `EnumSet` y `Set` es por contenido, así que dos jefes
    simultáneos no se pisan, porque el segundo ve `actuales != vistos` bajo el candado de escritura.
  - `PermisosCambiados` revierte sin haber escrito.
  - La regla de dependencia valida sobre lo pedido antes de abrir la transacción y no se puede saltar: sin «Ver» no
    queda guardado ningún permiso dependiente.
  - Sin cambios reales no escribe ni deja bitácora.
- **Permisos por omisión:** `registrarCajero` los guarda y solo se llama dentro de una transacción, tanto desde
  `crearCajero` como desde `ConfiguracionService.completar`. El alta del cajero y sus permisos son atómicos.
- **`PermisosDialogo`:** `PermisosCambiados` se captura antes que `ValidacionException` (orden correcto). Muestra los
  permisos actuales, los guarda como nuevos `vistos` y deja el aviso; un segundo guardado sin tocar nada devuelve esos
  mismos permisos. Los fallos técnicos dan mensaje claro y detalle a consola. El filtro de Enter vive en `cuerpo`, así
  que no afecta a «Cancelar» ni a «Guardar» enfocados. Las casillas dependientes se desmarcan y deshabilitan sin «Ver».
- **`UsuariosSeccion`:** el mapa de permisos se carga junto con la lista dentro de `intentar`. El botón se deshabilita
  con jefe o sin selección y también durante `ocupado`. El diálogo manda los `vistos` del mapa cargado: si está viejo,
  `cambiarPermisos` lo detecta. La columna muestra «Todos», «Ninguno» o «N de 6».
- **Pruebas:** cubren los permisos por omisión, quitar al instante, jefe sin filas, dependencia, otro jefe, cajero sin
  permiso para cambiar permisos o verlos, sin sesión, la migración y la vista con Enter.

## Hallazgos
1. [BAJA] `V11__permisos_usuario.sql` / `Permiso.porOmision`: al actualizar, todos los cajeros existentes reciben en
   silencio «Registrar entradas» y «Proveedores». Hoy no abre nada (G3b no usa `exigir` aún), pero cuando G3b entre,
   un cajero podrá registrar entradas con costo de factura sin que el dueño lo haya decidido. Es una decisión
   documentada, pero conviene que el jefe lo sepa (nota de la versión o un aviso en Usuarios al primer arranque) o que
   G3b lo deje claro en los textos.
2. [INFO] `PermisoDAOSQLite.guardar`: solo es atómico dentro de una transacción de quien llama, como dice el
   comentario. Un `if (!bd.enTransaccionActiva()) throw` lo haría imposible de usar mal. Hoy todos los llamantes de
   producción están dentro de una.
3. [INFO] `UsuarioService.cambiarPermisos`: la validación de dependencia corre antes de comprobar que quien llama es
   jefe, así que un cajero que invoque el método (imposible desde la interfaz) recibe primero el mensaje de dependencia
   y no el de falta de permiso. No afecta a la seguridad: ninguna ruta escribe sin pasar por `exigirJefe`.
4. [INFO] `Permisos.exigir` no revalida la dependencia con «Ver» en tiempo de ejecución; depende de que
   `cambiarPermisos` la mantenga, lo que hace. Si G3b agrega otra vía de escritura de permisos, debe pasar por ese
   mismo método.

Sobre las preguntas del alcance: las etiquetas y descripciones son claras para un dueño de abarrotes. En
`cambiarPermisos` y `exigir` no encontré un caso de concurrencia o de seguridad abierto.

Veredicto: APROBADO
