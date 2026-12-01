# Diseño del Punto de Venta

> Estado: **en preguntas** · Las respuestas del usuario se registran aquí y, una vez
> aprobado, este documento guía la implementación.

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

### Primera ejecución: asistente de configuración
Si no existe configuración guardada, la app abre un asistente en lugar del login:
1. Bienvenida (logo OKZO)
2. Tema: estación + claro/oscuro (vista previa en vivo)
3. Tamaño de letra (Pequeña 13 · Normal 15 · Grande 17 · Muy grande 20 px) y densidad (Compacta · Cómoda · Táctil)
4. Pantalla: ventana / maximizada / pantalla completa; navegación del admin: menú lateral / pestañas / tarjetas
5. Datos de la tienda y creación del **jefe** (PIN obligatorio, necesario para entrar después)

Todo esto se puede cambiar después en **Configuración → Apariencia**.

### Configuración técnica
- Los temas se hacen con **CSS de JavaFX y variables** (`-okzo-primario`, etc.). Hay un `.css` base
  más un archivo por estación y modo; cambiar de tema solo cambia la hoja de estilo.
- El tamaño de letra usa `-fx-font-size` en la raíz y medidas en `em`, así toda la interfaz escala igual.
- Las preferencias del puesto (tema, letra, pantalla) se guardan en un archivo local y los datos del negocio en la BD.
- La base de datos es **SQLite** y se accede detrás de interfaces DAO, para poder cambiar a MySQL o PostgreSQL sin tocar la lógica.
- Exportación a Excel con Apache POI.
- La impresión de tickets queda detrás de una interfaz `ServicioImpresion` sin implementar.

### Módulos
- **Login:** tarjetas de usuarios, se elige uno y se escribe su PIN en un teclado numérico (también funciona con el teclado normal).
- **Caja (trabajador):** apertura de caja con fondo inicial; escaneo con el lector; búsqueda (F2); cantidad (F3);
  pausar (F6) y reanudar (F7) ventas; cancelar (F8); devolución (F9); cobro (F12) con pagos combinados y cálculo del cambio;
  ventas del día; corte de caja (esperado contra contado, con diferencia).
- **Administrador (jefe):** inicio con ventas del día y alertas de stock bajo; productos; inventario (entradas, ajustes,
  stock mínimo); categorías; proveedores; clientes; usuarios; reportes; historial de cortes; configuración;
  exportar a Excel. También puede autorizar con su PIN las cancelaciones y devoluciones.

### Pendientes por confirmar
- A. ¿Venden productos **a granel o por kilo** (frijol, huevo, queso)? ¿Hay báscula?
- B. **Alcohol:** ¿bloqueamos la venta fuera del horario permitido y en días de ley seca? (horario configurable)
- C. ¿El jefe entra con PIN igual que los cajeros, o con contraseña?
- D. Archivo del logo (PNG o SVG) en `src/main/resources/com/pos/imagenes/`
