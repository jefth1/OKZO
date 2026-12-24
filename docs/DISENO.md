# Diseño del Punto de Venta

> Estado: **aprobado** (2026-11-30) y al día con la **versión 1.0.1** (ver el final). Las preguntas y respuestas
> originales se conservan como registro. El detalle de cada módulo está en `contexto/05-modulos.md`.

## A. Negocio
1. ¿Qué tipo de negocio es? (abarrotes, ferretería, papelería, restaurante, ropa, farmacia…)
2. ¿Cuántas cajas/computadoras usarán el sistema al mismo tiempo? (afecta la base de datos)
3. ¿Aproximadamente cuántos productos manejarán?

## B. Login
4. ¿Acceso con usuario + contraseña, o PIN numérico rápido para cajeros?
5. ¿Solo dos roles (trabajador / administrador) o se prevén más (ej. supervisor)?

## C. Panel de trabajador
6. ¿Qué debe poder hacer? (vender, buscar productos, cobrar, devoluciones, cancelar venta, ver sus ventas del día…)
7. ¿Usarán lector de código de barras?
8. ¿Formas de pago? (efectivo, tarjeta, transferencia, mixto)
9. ¿Apertura/corte de caja por turno?
10. ¿Imprimir ticket? ¿Impresora térmica (58 / 80 mm)?

## D. Panel de administrador
11. ¿Qué secciones necesita? (productos, inventario, usuarios, reportes de ventas, proveedores, categorías, clientes, configuración del negocio…)
12. ¿Control de inventario con alertas de stock bajo?
13. ¿Qué reportes? (ventas por día/semana/mes, por trabajador, productos más vendidos)
14. ¿Manejo de IVA / facturación?

## E. Apariencia
15. ¿Estilo visual? (claro, oscuro, ambos) ¿Colores de marca o logo?
16. ¿Navegación del admin: menú lateral, pestañas o tarjetas de inicio?
17. ¿Resolución/pantalla objetivo? ¿Pantalla táctil?

## F. Datos
18. ¿Base de datos local en un archivo (SQLite, sin instalar nada) o servidor (MySQL/PostgreSQL) para varias cajas?

---

## Respuestas (2026-11-30)
| # | Respuesta |
|---|-----------|
| 1 | Tienda de abarrotes llamada **OKZO** |
| 2 | Una sola caja |
| 3 | Canasta básica de México, snacks y bebidas alcohólicas |
| 4 | **PIN rápido** para cajeros |
| 5 | Solo dos roles: trabajador y **administrador = jefe** (también supervisa) |
| 6 | Todo: vender, buscar, cobrar, devoluciones, cancelar, ventas del día **+ pausar y reanudar venta** |
| 7 | Sí, lector de código de barras |
| 8 | Efectivo, tarjeta, transferencia **y pago combinado** |
| 9 | Sí, apertura y corte de caja por turno |
| 10 | Sin ticket por ahora; **dejar preparado** para impresora a futuro |
| 11 | Todas las secciones: productos, inventario, usuarios, reportes, proveedores, categorías, clientes, configuración |
| 12 | Sí, avisar cuando el stock esté por acabarse |
| 13 | Reportes por día, semana, mes, por trabajador y más vendidos |
| 14 | Sin IVA ni facturación |
| 15 | Tema claro y oscuro en configuración, **claro por defecto**. Ya tienen logo, pero aún no una paleta |
| 16 | La navegación (menú lateral, pestañas o tarjetas) se elige en ajustes |
| 17 | La interfaz se adapta a cualquier monitor desde la configuración |
| 18 | Base de datos local por ahora, **exportar a Excel**, y en el futuro conectar a un servidor |

## Decisiones de diseño

### Identidad: OKZO · "Ocaso de las cuatro estaciones"
- Cuatro temas, uno por estación, cada uno inspirado en un **ocaso**, con variante clara y oscura:
  **Primavera** (melocotón, rosa, lila), **Verano** (dorado, naranja, coral),
  **Otoño** (ámbar, terracota, vino), **Invierno** (azul hielo, malva, durazno).
- Colores suaves de fondo y uno llamativo para acciones (Cobrar, Agregar).
- La marca usa las dos "O" de OKZO como un sol que se oculta en el horizonte.
  El logo real del cliente va en el asistente, el login y la barra superior.
- No se usan los colores ni la imagen de OXXO: el nombre es un guiño, la identidad es propia.

### Primera ejecución (vigente)
1. **Configuración inicial** (si todavía no hay jefe): nombre de la tienda, la cuenta del **jefe** con su
   **contraseña** (mínimo 8 caracteres) y, si se quiere, los cajeros con su PIN de 4 dígitos. En una computadora nueva
   también se puede restaurar un respaldo («¿Ya usabas OKZO? Restaurar un respaldo»).
2. **Login.**
3. **Asistente de apariencia**, la primera vez que entra cada usuario:
   - estación y claro/oscuro, con vista previa;
   - tamaño de letra (Pequeña 13 · Normal 15 · Grande 17 · Muy grande 20 px) y densidad (Compacta · Cómoda · Táctil);
   - pantalla (ventana, maximizada o pantalla completa) y, para el jefe, la navegación del panel (menú lateral,
     pestañas o tarjetas).

Cada quien la cambia después con el botón **«Apariencia»** de la barra superior.

### Configuración técnica
- Los temas se hacen con **CSS de JavaFX y variables** (`-okzo-primario`, etc.): `base.css` lleva la forma y
  `GestorTema` genera la hoja de colores con la paleta de cada `Estacion` y modo (no hay un archivo por tema).
- El tamaño de letra usa `-fx-font-size` en la raíz y medidas en `em`, así toda la interfaz escala igual.
- Las preferencias del puesto (tema, letra, pantalla) se guardan en un archivo local y los datos del negocio en la BD.
- La base de datos es **SQLite** y se accede detrás de interfaces DAO, para poder cambiar a MySQL o PostgreSQL sin tocar la lógica.
- Exportación a Excel con Apache POI.
- El ticket se imprime desde la 1.2.0 (`core/impresion`): la venta se guarda primero y la impresora nunca la detiene.

### Módulos
- **Login:** tarjetas de usuarios; se elige uno y se escribe su PIN (cajeros, con teclado numérico en pantalla o el
  teclado normal) o su contraseña (jefe).
- **Caja (trabajador):** apertura de caja con fondo inicial; escaneo con el lector; búsqueda (F2); cantidad (F3);
  pausar (F6) y reanudar (F7) ventas; cancelar (F8); devolución (F9); cobro (F12) con pagos combinados y cálculo del cambio;
  ventas del día; corte de caja (esperado contra contado, con diferencia).
- **Administrador (jefe):** inicio con ventas del día y alertas de stock bajo; productos; inventario (entradas, ajustes,
  stock mínimo); categorías; proveedores; clientes; usuarios; reportes; historial de cortes; configuración;
  exportar a Excel. También autoriza con su contraseña las cancelaciones y devoluciones.

### Confirmaciones (2026-11-30) — diseño aprobado
- **A. Granel: sí.** Los productos tienen una unidad de venta (pieza o kg). En Caja, los de granel piden
  el peso con 3 decimales (`0.350 kg`) y el importe se calcula con el precio por kg. La báscula
  se captura a mano por ahora; su conexión queda abierta igual que la impresora.
- **B. Alcohol: sí, con bloqueo.** Los productos tienen la marca `es_alcohol`. El jefe configura el horario permitido
  y los días de ley seca. Fuera de ese horario, Caja no deja agregar el producto y muestra el motivo; también lo revisa
  al cobrar. El horario predeterminado debe revisarse contra el reglamento municipal vigente.
  **Desde la 1.0.1:** una tienda que actualiza desde la 1.0.0 (o restaura una copia de esa versión) empieza con el
  horario **sin confirmar** y Caja no vende alcohol hasta que el jefe lo revise y lo guarde en Configuración, aunque
  deje las mismas horas.
- **C. Jefe con contraseña** que él elige (mínimo 8 caracteres). Los cajeros usan PIN de 4 dígitos.
  Ambos se guardan con hash BCrypt. Tras 5 intentos fallidos el usuario se bloquea 30 segundos.
- **D. Logo:** el usuario lo entrega después. Mientras tanto se usa la marca de texto "OKZO".
- **Estación predeterminada: Invierno** (claro). Se usa en la configuración inicial y en el login.
- **Apariencia por trabajador:** cada usuario tiene su propia apariencia (estación, modo, letra,
  densidad, pantalla y, en el jefe, navegación). La primera vez que entra se abre el asistente
  de apariencia; después se aplica sola al iniciar sesión y se cambia con el botón "Apariencia".

### Flujo de arranque (Módulo 1)
```
Inicio ─┬─ ¿hay jefe registrado? ── no ──► Configuración inicial (tienda, jefe + contraseña, cajeros opcionales)
        └─ sí ──► Login (tarjetas de usuarios → PIN o contraseña)
                     └─► ¿el usuario ya tiene apariencia? ── no ──► Asistente de apariencia
                                                         └─ sí ──► Panel según rol (Caja / Jefe)
```

### Ajuste técnico de temas
Las paletas viven en una sola fuente, el enum `Estacion` en Java. `GestorTema` genera con ellas la hoja de colores
(variables `-okzo-*`) como *data URI*, y `base.css` define los estilos usando esas variables.
Así los colores de la interfaz y los del dibujo del ocaso nunca se desfasan.

### Versión 1.0.1 (2026-12) · la que se vende a las tiendas
- **Datos seguros:**
  - una sola ventana de OKZO por computadora;
  - la base vive en `~/.okzo/datos/`;
  - respaldo automático en cada corte y antes de actualizar, y respaldo manual a la carpeta que se elija (p. ej. una USB);
  - restaurar un respaldo desde Configuración o, en una computadora nueva, desde la configuración inicial;
  - una versión más nueva de la base no se abre con una versión vieja de OKZO.
- **Caja:**
  - el jefe también vende en su caja («Caja» en la barra) y vuelve al panel sin perder el ticket;
  - el corte compara el resumen completo;
  - se confirma un cambio grande;
  - al reanudar una venta se avisa si cambió el precio;
  - la búsqueda F2 recuerda lo elegido.
- **El cajero cuida los productos cuando el jefe no está:**
  - el jefe elige con casillas, por cajero, qué puede hacer: ver productos e inventario (sin costos), registrar
    entradas, agregar proveedores, dar de alta y editar productos, ajustar existencias, cambiar precios y costos;
  - en Caja, «Productos  F5» abre su panel con solo esas secciones;
  - lo que da de alta un cajero queda **«Por aprobar»**: Caja no lo vende hasta que el jefe lo revisa y lo aprueba
    (Inicio dice cuántos hay);
  - el cajero puede marcar un producto como bebida alcohólica, pero solo el jefe quita la marca.
- **Pulido:**
  - lo agotado se marca para resurtir aunque no tenga mínimo;
  - Productos filtra con «Mostrar»;
  - Inicio pone la semana y el stock lado a lado si hay ancho.
