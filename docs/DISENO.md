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

## Respuestas
_(pendiente)_
