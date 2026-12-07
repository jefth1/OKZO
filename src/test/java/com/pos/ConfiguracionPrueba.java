package com.pos;

import com.pos.core.dao.ReglaAlcoholDAO.Horario;
import com.pos.core.service.ConfiguracionService.CajeroNuevo;
import com.pos.core.service.ConfiguracionService.DatosConfiguracionInicial;
import com.pos.core.service.ReglaAlcoholService;
import java.util.List;

/**
 * Datos de configuración inicial para las pruebas. El horario sugerido se pone aquí y no en el código de producción:
 * allá el horario siempre viene de lo que el jefe revisó en pantalla.
 */
public final class ConfiguracionPrueba {

    private ConfiguracionPrueba() {
    }

    /** Con el horario de alcohol sugerido (10:00 a 22:00), como si el jefe lo dejara tal cual. */
    public static DatosConfiguracionInicial datos(String tienda, String jefe, String contrasena, String confirmacion,
                                                  List<CajeroNuevo> cajeros) {
        return datos(tienda, jefe, contrasena, confirmacion, cajeros, ReglaAlcoholService.SUGERIDO);
    }

    public static DatosConfiguracionInicial datos(String tienda, String jefe, String contrasena, String confirmacion,
                                                  List<CajeroNuevo> cajeros, Horario horario) {
        return new DatosConfiguracionInicial(tienda, jefe, contrasena, confirmacion, cajeros, horario);
    }
}
