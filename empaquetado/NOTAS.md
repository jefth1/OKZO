## OKZO 1.2.5 · Punto de venta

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

### Qué hay de nuevo en la 1.2.5

- **Al cobrar, un Enter de más ya no da por recibido lo que falta.** Si te dan $200 de $280, dice «Falta: $80.00» y espera:
  escribe cuánto más te dieron, o elige cómo pagan el resto (F5 a F8). Cobrar exacto sigue siendo F12 y Enter.
- **Lo que no entró a la venta no se te pasa.** Si el lector leyó un código que no existe y seguiste con lo demás, F12 te lo
  recuerda una vez. El aviso ya no se queda en la venta siguiente.
- **Si los números de la derecha no escriben, OKZO te dice por qué:** la tecla Bloq Num está apagada. Antes, 5 y Enter dejaba
  una sola pieza sin avisar, y el punto borraba el producto.
- **La primera vez que entra un cajero**, Enter guarda y lo lleva a trabajar; antes podía regresarlo al inicio de sesión.
- Después de usar + o −, ya no se ofrece agregar el producto del número que habías tecleado.
- En las ventanas, la marca del campo donde estás escribiendo se ve completa.

### Lo que trajo la 1.2.4

- **En Caja, un número y Enter es la cantidad. Siempre.** Escaneas, tecleas 5, das Enter y quedan 5; ya no se agrega otro
  producto porque su código sea 5. Si quieres vender el del código 5, teclea **\*5** (y **3\*5** para tres).
- **Todos los botones a la vista, con su tecla dibujada.** Vender, cobrar, recibir mercancía, el corte: todo se puede hacer
  sin tocar el ratón. En cualquier ventana, la tecla que ves en un botón funciona.
- **Productos, Inventario y Categorías son una sola pantalla.** Escaneas un producto y desde ahí cambias su precio (Enter) o
  registras lo que llegó (Ctrl+E). Lo de vez en cuando está en «Ver más» (F9). F3 y F4 la abren.
- El precio de **mayoreo**, los **paquetes** y las **categorías** se ponen al editar el producto.
- **OKZO cuida los errores de dedo.** Pregunta antes de guardar un precio que cambia mucho, un costo mayor que el precio, un
  producto que ya tienes o mil piezas de entrada.
- **Si un código no entró a la venta, suena** y el aviso se queda hasta que lo resuelves. Escanear con una ventana abierta ya
  no escribe el código como si fuera dinero.
- **Corregido:**
  - Los códigos que empiezan con cero, traídos de Abarrotes Punto de Venta, ya se encuentran al escanearlos.
  - Al abrir algunas ventanas, el cursor no quedaba listo para escribir.
  - Con el reloj de la computadora atrasado, se podía borrar el respaldo más reciente.
  - Una compra «Con otro dinero» ya solo la registra el jefe.

### Lo que trajo la 1.2.3

- **Más sencilla.** Cada pantalla abre con lo necesario y arriba a la derecha dice **«Ver más»**: ahí están las demás
  columnas, cifras y botones. OKZO recuerda cómo la deja cada persona.
- **La cantidad se teclea en su renglón**, sin abrir ninguna ventana. Lo que va por kilo queda en la lista esperando su peso.
- **El cambio en grande** al terminar de cobrar, hasta que escaneas lo siguiente.
- El corte de caja pide solo contar el dinero; «Ver cómo salió» muestra las cuentas.
- Configuración es una lista corta: toca cada apartado para abrirlo. Apariencia y Cerrar sesión están en el menú con tu nombre.

### Lo que trajo la 1.2.2

- **Caja acomodada como Abarrotes Punto de Venta.** Quien viene de ese programa encuentra los mismos botones, en el mismo
  lugar y con las mismas teclas. **Si ya usabas OKZO, varias teclas cambiaron:**

  | Tecla | Qué hace |
  |---|---|
  | F1 · F2 · F3 y F4 | Ventas · Clientes (fiado y abonos) · Productos |
  | Ins · Ctrl+P | Varios (la cantidad) · Artículo común |
  | F10 · F11 · Supr | Buscar · Mayoreo · Borrar artículo |
  | F7 · F8 | Entradas · Salidas de dinero |
  | F5 · F6 | Cambiar de ticket · Dejar pendiente |
  | F9 · F12 | Ventas del día y devoluciones · Cobrar |
  | + y − | Cambian la cantidad del renglón elegido |

- También puedes escribir **5\*código** para agregar cinco. Los tickets pendientes se ven en pestañas.
- **Trae tus productos de Abarrotes Punto de Venta.** En **Productos → «Ver más» → «Importar productos…»** eliges su archivo
  `pdvdata.fdb` y ves qué va a pasar antes de guardar. Pasan los productos con su departamento, precio, costo, mínimo y
  existencia. Los clientes y las ventas no pasan.
- **Artículo común:** cobra algo que no está dado de alta escribiendo su nombre y su precio.
- **Precio de mayoreo:** se pone en **Productos**, al editar el producto, y en Caja se aplica con F11.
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
- **Six, cajas y sueltos.** En **Productos**, al editar uno, abre **«Más datos» → «Paquetes (six, caja…)»** y pon el precio
  y el código del six, la caja o la cajetilla. Se vende el paquete o la pieza y todo sale de la misma existencia.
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
