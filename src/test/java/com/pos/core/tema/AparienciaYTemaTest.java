package com.pos.core.tema;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.pos.BaseDatosPrueba;
import com.pos.core.service.AparienciaService;
import com.pos.core.tema.Opciones.Densidad;
import com.pos.core.tema.Opciones.ModoColor;
import com.pos.core.tema.Opciones.TamanoLetra;
import java.lang.reflect.RecordComponent;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class AparienciaYTemaTest {

    @TempDir
    Path carpeta;

    @Test
    void todasLasPaletasTienenColoresHexValidos() throws Exception {
        for (Estacion e : Estacion.values()) {
            for (ModoColor m : ModoColor.values()) {
                Paleta p = e.paleta(m);
                for (RecordComponent rc : Paleta.class.getRecordComponents()) {
                    String valor = (String) rc.getAccessor().invoke(p);
                    assertTrue(valor.matches("#[0-9A-F]{6}"), e + "/" + m + "/" + rc.getName() + " = " + valor);
                }
            }
        }
    }

    @Test
    void laHojaDeColoresDefineLasVariablesQueUsaBaseCss() {
        String css = GestorTema.cssColores(Apariencia.PREDETERMINADA);
        for (String v : new String[]{"fondo", "superficie", "superficie-2", "texto", "texto-suave", "linea",
                "primario", "texto-primario", "acento", "cielo-1", "cielo-2", "cielo-3", "texto-cielo", "error"}) {
            assertTrue(css.contains("-okzo-" + v + ":"), "Falta -okzo-" + v);
        }
        // Invierno claro es el tema de la tienda
        assertTrue(css.contains("-okzo-primario: #4A66A8;"));
    }

    @Test
    void cadaUsuarioGuardaSuPropiaApariencia() {
        BaseDatosPrueba datos = new BaseDatosPrueba(carpeta);
        int ana = datos.cajero("Ana", "4821").id();
        int luis = datos.cajero("Luis", "1357").id();
        AparienciaService servicio = new AparienciaService(datos.apariencias);

        assertTrue(servicio.obtener(ana).isEmpty(), "Primera vez: debe abrir el asistente");

        Apariencia deAna = Apariencia.PREDETERMINADA.conEstacion(Estacion.OTONO).conModo(ModoColor.OSCURO)
                .conLetra(TamanoLetra.GRANDE).conDensidad(Densidad.TACTIL);
        servicio.guardar(ana, deAna);
        servicio.guardar(luis, Apariencia.PREDETERMINADA);
        servicio.guardar(ana, deAna.conLetra(TamanoLetra.MUY_GRANDE)); // actualizar no duplica

        assertEquals(deAna.conLetra(TamanoLetra.MUY_GRANDE), servicio.obtener(ana).orElseThrow());
        assertEquals(Apariencia.PREDETERMINADA, servicio.obtener(luis).orElseThrow());
    }

    @Test
    void unaOpcionGuardadaQueYaNoExisteUsaLaPredeterminada() {
        BaseDatosPrueba datos = new BaseDatosPrueba(carpeta);
        int ana = datos.cajero("Ana", "4821").id();
        datos.apariencias.guardar(ana, Apariencia.PREDETERMINADA.conEstacion(Estacion.OTONO));
        // Simula una versión futura que renombró la densidad
        datos.bd.usar(c -> c.createStatement().executeUpdate(
                "UPDATE apariencia_usuario SET densidad = 'ESPACIOSA' WHERE usuario_id = " + ana));

        Apariencia leida = datos.apariencias.buscar(ana).orElseThrow();
        assertEquals(Estacion.OTONO, leida.estacion());
        assertEquals(Apariencia.PREDETERMINADA.densidad(), leida.densidad());
    }
}
