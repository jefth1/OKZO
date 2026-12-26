## OKZO 1.2.3 · Punto de venta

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

### Qué hay de nuevo en la 1.2.3

- **Más sencilla.** Cada pantalla abre con lo necesario y arriba a la derecha dice **«Ver más»**: ahí están las demás
  columnas, cifras y botones. OKZO recuerda cómo la deja cada persona.
- **Vender varios es más rápido.** Escanea y teclea cuántos son: la cantidad cambia en su renglón, sin abrir ninguna ventana.
  Lo que va por kilo queda en la lista esperando su peso y se teclea ahí mismo. Si escribes un código a mano, OKZO lo
  distingue. Con **Ins** o doble clic también cambias la cantidad de cualquier renglón.
- **Caja más limpia.** Quedan el código, la lista, la cantidad y cobrar. Lo demás está en **«Más opciones»**, acomodado como
  en Abarrotes Punto de Venta, y las teclas funcionan igual aunque no esté desplegado.
- **El cambio en grande** al terminar de cobrar, hasta que escaneas lo siguiente.
- El corte de caja pide solo contar el dinero; «Ver cómo salió» muestra las cuentas.
- Configuración es una lista corta: toca cada apartado para abrirlo. Apariencia y Cerrar sesión están en el menú con tu nombre.
- **Corregido:** al elegir un producto y luego otro, las letras del primero se quedaban oscuras y en modo oscuro no se leían.

### Lo que trajo la 1.2.2

- **Caja acomodada como Abarrotes Punto de Venta.** Quien viene de ese programa encuentra los mismos botones, en el mismo
  lugar y con las mismas teclas. **Si ya usabas OKZO, varias teclas cambiaron:**

  | Tecla | Qué hace |
  |---|---|
  | F1 · F2 · F3 · F4 | Ventas · Clientes (fiado y abonos) · Productos · Inventario |
  | Ins · Ctrl+P | Varios (la cantidad) · Artículo común |
  | F10 · F11 · Supr | Buscar · Mayoreo · Borrar artículo |
  | F7 · F8 | Entradas · Salidas de dinero |
  | F5 · F6 | Cambiar de ticket · Dejar pendiente |
  | F9 · F12 | Ventas del día y devoluciones · Cobrar |
  | + y − | Cambian la cantidad del renglón elegido |

- También puedes escribir **5\*código** para agregar cinco. Los tickets pendientes se ven en pestañas.
- **Trae tus productos de Abarrotes Punto de Venta.** En **Inventario → «Ver más» → «Importar productos…»** eliges su archivo
  `pdvdata.fdb` y ves qué va a pasar antes de guardar. Pasan los productos con su departamento, precio, costo, mínimo y
  existencia. Los clientes y las ventas no pasan.
- **Artículo común:** cobra algo que no está dado de alta escribiendo su nombre y su precio.
- **Precio de mayoreo:** se pone en **Productos → «Mayoreo»** y en Caja se aplica con F11.
- **Al cobrar**, F1 imprime el ticket, F2 solo registra la venta y F4 agrega una nota al ticket. El cambio se ve mientras
  escribes con cuánto te pagan.
- Tú decides qué cajeros pueden usar el artículo común y el mayoreo, en **Usuarios → Permisos**. Al actualizar, todos pueden.

### Lo que trajo la 1.2.1

- **El logo de tu tienda en el ticket.** En **Configuración → Ticket → «Elegir imagen…»** eliges un PNG o JPG; sale hasta
  arriba de los tickets y los recibos de abono, y ahí mismo ves cómo queda.
- Las impresoras térmicas solo imprimen en negro: se ve mejor un logo sencillo, sobre fondo claro.
- Si tu logo ya trae el nombre de la tienda, desmarca «Imprimir también el nombre de la tienda en letras».

### Lo que trajo la 1.2.0

- **Ticket impreso.** En **Configuración → Ticket** eliges la impresora (térmica de 80 o 58 mm, o una normal), los datos
  de tu tienda y el mensaje final; ahí mismo ves cómo queda. Sale en cada cobro o solo cuando lo pides, y
  puede abrir el cajón de dinero.
- **Fiado.**
  - Tú decides, en **Clientes**, a quién se le fía y hasta cuánto. Si se pasa, Caja pide tu contraseña.
  - Al cobrar, «Fiado» es una forma de pago más: puede dejar una parte y deber el resto.
  - En Caja, con **F2**, ves cuánto debe cada quien y recibes sus abonos; los de efectivo ya cuentan en el corte.
- **Six, cajas y sueltos.** En **Productos → «Paquetes (six, caja…)»** pones el precio y el código del six, la caja o la
  cajetilla. Se vende el paquete o la pieza y todo sale de la misma existencia.
- Al recibir mercancía puedes escribir **3x24** si llegaron 3 cajas de 24.

### Al actualizar

Si tienes la 1.1.0 o una más nueva, **Inicio te ofrece esta versión** y la instala con un botón. Desde una versión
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
