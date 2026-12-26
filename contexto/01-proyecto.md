# 01 · El proyecto

## Qué es
**OKZO** es una tienda de abarrotes de barrio en Tampico, Tamaulipas (México). El nombre es un guiño
a OXXO, pero la identidad es propia: **no se usan los colores, logos ni la imagen de OXXO**.

Este proyecto es su **punto de venta de escritorio** en JavaFX: una sola caja, un dueño (el "jefe")
y varios cajeros.

## Qué vende
Canasta básica mexicana (leche, huevo, tortillas, frijol, arroz, aceite…), snacks, refrescos y
**bebidas alcohólicas**. Parte de lo que vende es **a granel o por kilo** (frijol, queso, huevo suelto).

## El resultado que busca el dueño
- Una caja **rápida** para el cajero: escanear, cobrar y seguir. Con lector de código de barras.
- **Control del dinero**: apertura y corte de caja por turno, pagos en efectivo, tarjeta,
  transferencia o combinados.
- **Control del inventario**: aviso cuando un producto está por acabarse para resurtir.
- **Reportes** del día, la semana y el mes, por trabajador y de lo más vendido; **exportar a Excel**.
- Una interfaz **bonita, suave y llamativa**, basada en un **ocaso de cada estación del año**.
  Cada trabajador la ajusta a su gusto: estación, modo claro u oscuro, letra, densidad y pantalla.
- Lista para crecer: hoy usa una base de datos local; mañana, un servidor. Báscula después.

## Personas
| Persona | Rol en el sistema | Cómo entra | Qué hace |
|---------|-------------------|------------|----------|
| Cajero (Ana, Luis…) | `TRABAJADOR` | PIN de 4 dígitos | Vende, cobra, pausa ventas, hace su corte |
| Jefe (dueño) | `ADMINISTRADOR` | Contraseña que él elige (≥ 8) | Todo lo anterior + administra y supervisa; autoriza cancelaciones y devoluciones |

## Decisiones tomadas (no reabrir sin preguntar al dueño)
1. Una sola caja; base de datos **SQLite local**, preparada para cambiar a servidor (DAO por interfaz).
2. Solo dos roles. El jefe autoriza con su contraseña las operaciones delicadas.
3. **Granel:** productos por pieza o por kg; el peso se captura a mano con 3 decimales (la báscula llega después).
4. **Alcohol:** se bloquea su venta fuera del horario permitido y en días de ley seca, ambos configurables por el jefe.
5. **Sin IVA ni facturación.**
6. **Ticket impreso** desde la 1.2.0: el jefe elige la impresora y si sale en cada cobro o solo cuando se pide.
7. Tema de la tienda: **Invierno claro**. Cada trabajador elige su propia apariencia (asistente la primera vez y después en el menú con su nombre).
8. El logo real lo entrega el dueño después; mientras tanto se usa la palabra "OKZO".
9. Exportación a Excel con Apache POI.
10. Idioma de la interfaz y del código (nombres y comentarios): **español**.
11. OKZO no es solo el punto de venta: es el **administrador completo de la tienda**. Debe decir con claridad cuánto se
    gana, en qué se va el dinero y cuánto se invierte en mercancía (1.1.0).
12. **Fiado** (1.2.0): el jefe autoriza cliente por cliente y le pone límite; pasarse pide su contraseña.
13. El cliente de referencia es una **tienda de la esquina** tipo Oxxo: casi todo es producto con código y se vende por
    pieza, six, caja o cajetilla; la fruta y la verdura son lo menos. La báscula conectada **no** es prioridad.
14. **Caja se acomoda como Abarrotes Punto de Venta 2.12** (1.2.2), el programa que ya usa el cliente: mismos botones,
    mismo lugar y mismas teclas, con el aspecto de OKZO. **Todos los botones se ven siempre** (en la 1.2.3 se escondieron tras
    «Más opciones» y el dueño no lo quiso). Un botón nuevo no se queda con una de esas teclas.
15. **Minimalista** (1.2.3): a la vista, solo lo útil; lo demás, en un desglose. Antes de agregar algo a una pantalla,
    decidir si va a la vista o en «Ver más». Lo que se puede capturar en la misma pantalla (la cantidad, el peso) no abre
    una ventana. Caja es la excepción: enseña todos sus botones (decisión 14).
16. **Casi sin ratón** (1.2.4): la tienda no tiene pantalla táctil y quien atiende no debería buscar el ratón. Todo lo
    frecuente tiene su tecla, dibujada en su botón.
17. En Caja, **un número y Enter es la cantidad y nunca agrega un producto** (1.2.4). La cantidad se teclea en su renglón: ni
    ventana ni números en la pantalla. Un código corto se agrega con asterisco: `*5`.
18. **Productos, Inventario y Categorías son una sola pantalla** (1.2.4), «Productos».

## Preguntas abiertas para el dueño
- Horario permitido de venta de alcohol en Tampico (se dejó 10:00 a 22:00 provisional).
- ¿Qué impresora de tickets tiene la tienda, y de qué ancho (58 u 80 mm)? ¿Tiene cajón de dinero conectado a ella?
- ¿Vende sueltos (cigarros, latas) y con qué precios?
