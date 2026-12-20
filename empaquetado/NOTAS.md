## OKZO 1.1.0 · Punto de venta

Cada archivo trae **todo lo necesario para funcionar** (incluye su propio Java): no hay que instalar nada más.

### Descargas

| Sistema | Archivo | Cómo usarlo |
|---|---|---|
| **Windows** (recomendado) | `OKZO-…-windows-instalador.exe` | Doble clic e instalar. Queda en el menú Inicio y en el escritorio. No pide permisos de administrador. |
| Windows (sin instalar) | `OKZO-…-windows-portable.zip` | Descomprimir y abrir `OKZO\OKZO.exe`. |
| **Ubuntu / Debian / Mint** | `okzo_…_amd64.deb` | Doble clic (o `sudo apt install ./okzo_…_amd64.deb`). Queda en el menú de aplicaciones. |
| Cualquier Linux | `OKZO-…-linux.tar.gz` | `tar -xzf OKZO-…-linux.tar.gz` y abrir `OKZO/bin/OKZO`. |

> Windows puede mostrar «Windows protegió su PC» porque el instalador no está firmado: elige
> **Más información → Ejecutar de todas formas**.

### Qué hay de nuevo

OKZO ahora también **administra la tienda**: cuánto ganas, en qué se va el dinero y cuánto inviertes.

- **Entradas y salidas de dinero:** en Caja, con **F11**, anota lo que sale (pagar a un proveedor, la luz, lo que se
  lleva el jefe) y lo que entra (cambio, otros ingresos). El corte ya lo toma en cuenta: pagarle a un proveedor con
  dinero de la caja deja de verse como faltante.
- **Proveedores:**
  - qué días viene cada uno (Inicio te dice quién te visita hoy) y cuándo es su próxima visita;
  - qué productos le compras, cuántos quedan y a cuánto te los dio la última vez;
  - cuánto le has comprado este mes y en total, y cuánto le debes;
  - **Registrar compra:** sus productos ya salen en la lista; escribes cuántos llegaron y entran solos al inventario.
- **Dinero** (nueva sección del jefe): ventas, costo, gastos y **ganancia** del día, la semana, el mes o las fechas que
  elijas; aparte, lo **invertido en mercancía**. Se exporta a Excel.
- **OKZO se actualiza solo:** cuando salga una versión nueva, Inicio te avisa, te dice qué trae y la instala con un
  botón. Tú decides cuándo.

### Al actualizar

**Esta vez descárgala de aquí e instálala encima de la que tienes, con OKZO cerrado.** Las siguientes ya te las ofrece
OKZO.

Tus datos se conservan y antes se guarda un respaldo. Las entradas de mercancía que ya tenías con costo cuentan como
compras desde el primer día.

- **Revisa los permisos:** tus cajeros reciben «Entradas y salidas de dinero». Inicio te lo recuerda; se cambia en
  **Usuarios → Permisos**.
- **Anota los días** de tus proveedores en **Proveedores → Editar**.
- Si vienes de la 1.0.0, Caja no vende alcohol hasta que confirmes el horario en **Configuración → Venta de alcohol**.
- Después de actualizar, las versiones anteriores ya no abren esos datos.

### Respalda fuera de la computadora

Entra a **Configuración → Respaldos**, pulsa **«Respaldar en otra carpeta…»** y elige la memoria USB («Respaldar
ahora» guarda en la computadora). Guárdala en un lugar seguro: la copia trae los datos de la tienda.

**No imprime tickets** en esta versión: la venta se cobra y se registra igual.
