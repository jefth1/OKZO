VEREDICTO: CAMBIOS

Verificación de ac19097: 193 pruebas. MEDIA: el temporal no se borraba si fallaba la escritura o el chmod, y un
chmod con IOException (USB, red) tumbaba la exportación → corregido. BAJA: commit después de publicar (resuelto con
la constancia previa), `SegundoPlano` sin atrapar `Error`, `Sesion` sin volatile, `actual` leído en segundo plano,
marcador interno como nombre → todo corregido.
