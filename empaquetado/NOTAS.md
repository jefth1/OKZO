## OKZO 1.0.1 · Punto de venta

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

- **Tus datos, más seguros:**
  - respaldo automático en cada corte y antes de actualizar;
  - «Respaldar en otra carpeta…» para guardar una copia en una memoria USB;
  - restaurar un respaldo;
  - OKZO no se abre dos veces en la misma computadora.
- **El cajero cuida los productos cuando no estás:**
  - en **Usuarios → Permisos** eliges qué puede hacer cada cajero: ver inventario (sin costos), registrar entradas,
    agregar proveedores, dar de alta y editar productos, ajustar existencias, cambiar precios;
  - en Caja abre «Productos» con **F5**;
  - lo que da de alta un cajero no se vende hasta que lo apruebas; Inicio te dice cuántos hay.
- **Caja:**
  - el jefe también vende en su caja;
  - el corte compara el resumen completo;
  - se pide confirmar un cambio grande;
  - al reanudar una venta se avisa si cambió un precio.
- **Inventario:** lo agotado se marca para resurtir aunque no tenga mínimo.

### Al actualizar desde la 1.0.0

Tus datos se conservan: OKZO los mueve a `.okzo/datos` y antes guarda un respaldo.

- **Confirma el horario de alcohol:** Caja no vende bebidas alcohólicas hasta que entres a **Configuración → Venta de
  alcohol**, revises el horario y lo guardes (aunque dejes las mismas horas). Inicio te lo recuerda.
- **Revisa los permisos:** tus cajeros reciben los de omisión (ver inventario, registrar entradas y agregar
  proveedores). Inicio te lo recuerda.
- **Volver a la 1.0.0** solo es posible antes de vender con la 1.0.1: ver el README del proyecto.

### Respalda fuera de la computadora

Entra a **Configuración → Respaldos**, pulsa **«Respaldar en otra carpeta…»** y elige la memoria USB («Respaldar
ahora» guarda en la computadora). Guárdala en un lugar seguro: la copia trae los datos de la tienda.

**No imprime tickets** en esta versión: la venta se cobra y se registra igual.
