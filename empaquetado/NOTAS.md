## OKZO 1.2.1 · Punto de venta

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

### Qué hay de nuevo en la 1.2.1

- **El logo de tu tienda en el ticket.** En **Configuración → Ticket → «Elegir imagen…»** eliges un PNG o JPG; sale hasta
  arriba de los tickets y los recibos de abono, y ahí mismo ves cómo queda.
- Las impresoras térmicas solo imprimen en negro: se ve mejor un logo sencillo, sobre fondo claro.
- Si tu logo ya trae el nombre de la tienda, desmarca «Imprimir también el nombre de la tienda en letras».

### Lo que trajo la 1.2.0

- **Ticket impreso.** En **Configuración → Ticket** eliges la impresora (térmica de 80 o 58 mm, o una normal), los datos
  de tu tienda y el mensaje final; ahí mismo ves cómo queda. Sale en cada cobro o solo cuando lo pides con **Ctrl+P**, y
  puede abrir el cajón de dinero.
- **Fiado.**
  - Tú decides, en **Clientes**, a quién se le fía y hasta cuánto. Si se pasa, Caja pide tu contraseña.
  - Al cobrar, «Fiado» es una forma de pago más: puede dejar una parte y deber el resto.
  - En Caja, con **F1**, ves cuánto debe cada quien y recibes sus abonos; los de efectivo ya cuentan en el corte.
- **Six, cajas y sueltos.** En **Productos → «Paquetes (six, caja…)»** pones el precio y el código del six, la caja o la
  cajetilla. Se vende el paquete o la pieza y todo sale de la misma existencia.
- Al recibir mercancía puedes escribir **3x24** si llegaron 3 cajas de 24.

### Al actualizar

Si tienes la 1.1.0 o la 1.2.0, **Inicio te ofrece esta versión** y la instala con un botón. Desde una versión
anterior, descárgala de aquí e instálala encima, con OKZO cerrado. Tus datos se conservan y antes se guarda un respaldo.

- **Haz la prueba de tu impresora** en Configuración → Ticket → «Imprimir prueba». Si salen letras raras, marca
  «Imprimir sin acentos».
- **Revisa los permisos** si vienes de la 1.1.0: tus cajeros reciben «Fiar y recibir abonos», pero no pueden fiarle a nadie hasta que marques a
  qué clientes. Se cambia en **Usuarios → Permisos**.
- **¿Ya te deben?** Anótalo en **Clientes → «Ver su cuenta»**, con lo que dice tu libreta.
- Para vender sueltos, el producto debe ser la pieza (el cigarro) y la cajetilla, su paquete.
- Después de actualizar, las versiones anteriores ya no abren esos datos.

### Respalda fuera de la computadora

Entra a **Configuración → Respaldos**, pulsa **«Respaldar en otra carpeta…»** y elige la memoria USB («Respaldar
ahora» guarda en la computadora). Guárdala en un lugar seguro: la copia trae los datos de la tienda.
