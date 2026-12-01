# Sección C (Jefe: productos, categorías e inventario) · Resumen de revisión — APROBADO

| Ronda | Astra (interfaz) | Sol (UX y seguridad) | Sonnet (código) |
|-------|------------------|----------------------|-----------------|
| 1 | Cambios (3 media, 2 baja) | Cambios (3 alta, 4 media, 1 baja) | **Aprobado** (6 baja, corregidos) |
| 2 | Cambios (1 media, 1 baja) | Cambios (2 alta, 3 media) | **Aprobado** (3 baja, corregidos) |
| 3 | Cambios (1 media, 1 baja) | Cambios (2 alta, 2 media) | **Aprobado** (2 baja, corregidos) |
| 4 | **Aprobado** (1 baja) | Cambios (2 alta, 1 baja) | **Aprobado** (2 baja) |
| 5 | Cambios (1 media, 1 baja) | Cambios (1 alta, 1 baja) | **Aprobado** |
| 6 | Cambios (1 media) | Cambios (1 alta) | **Aprobado** (1 baja) |
| 7 | Cambios (2 media) | Cambios (1 media) | **Aprobado** (1 baja, corregido y verificado) |
| 8 | Cambios (1 media) | Cambios (1 media) | **Aprobado** (1 baja) |
| 9 | **Aprobado** (1 baja) | **Aprobado** (1 baja) | **Aprobado** |
| 10 / final | **Aprobado** (1 baja, corregido) | **Aprobado** (1 baja, corregido) | **Aprobado** (verificación del último cambio aprobada) |

(Las rondas 2 y 7 de Codex se repitieron tras su límite de uso; desde la 4, rondas de verificación.)

## Lo más importante que cambió gracias a la revisión
- **Unidad (pieza/kilo) protegida en todos lados:** fija con movimientos o ventas en pausa; Caja la vuelve a revisar
  al agregar, subir una cantidad y cobrar; entradas y ajustes mandan la unidad con que se capturó.
- **Edición concurrente sin pisar cambios:** el servicio compara contra lo que el formulario abrió y devuelve la
  versión que comparó; el formulario se pone al día con ella, conserva lo del jefe y pide revisar lo que cambió en
  ambas ventanas. **Cada valor recuerda en qué unidad está pensado** y se confirma explícitamente si se guardaría en
  otra (también al cambiar de pieza a kilo sin conflicto, y la existencia inicial del alta).
- **Inventario con referencia:** el conteo físico detecta cualquier movimiento intermedio (último movimiento, no solo
  el saldo); una merma negativa se revisa si la existencia cambió; el aviso trae el estado comparado.
- **Alertas completas:** existencias negativas siempre como "por resurtir" (lo más urgente primero).
- **Bitácora:** alta, cambio de precio y de costo (también por entrada), desactivar/reactivar, ajustes.
- **Búsqueda** sin mayúsculas ni acentos (también F2 de Caja); historial por páginas con cursor.
- **Pantalla:** tres navegaciones (menú lateral, pestañas, tarjetas), tablas que no cortan cifras (anchos en em,
  desplazamiento), densidad táctil también en selectores y casillas, aviso tras recargar, renglón elegido a la vista.
- **Encontrado al probar:** nombres de categoría con acentos duplicables (NOCASE de SQLite solo ASCII); aviso
  `aviso` con contraste insuficiente sobre el renglón elegido (se oscureció); mensaje del diálogo recortado.

Pruebas al cierre: 138 (suite completa dos veces seguidas, sin fallos). Capturas: `target/capturas/9-*`.
Regla de proceso agregada: mientras un revisor corre pruebas, Opus no corre Maven ni cambia archivos.
