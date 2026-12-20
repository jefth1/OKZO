package com.pos.core.service;

import com.pos.core.dao.BitacoraDAO;
import com.pos.core.dao.ReglaAlcoholDAO;
import com.pos.core.dao.ReglaAlcoholDAO.DiaLeySeca;
import com.pos.core.dao.ReglaAlcoholDAO.Horario;
import com.pos.core.dao.TiendaDAO;
import com.pos.core.db.ConexionBD;
import com.pos.core.model.Evento;
import com.pos.core.model.Usuario;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;

/**
 * Configuración de la tienda que hace el jefe: nombre, horario permitido de alcohol y días de ley
 * seca. Cada cambio queda en la bitácora. Caja aplica las reglas de alcohol al instante.
 */
public class TiendaService {

    public static final int MAX_NOMBRE = 40;
    public static final int MAX_MOTIVO = 80;

    private final ConexionBD bd;
    private final TiendaDAO tienda;
    private final ReglaAlcoholDAO alcohol;
    private final Permisos permisos;
    private final BitacoraDAO bitacora;
    private final Clock reloj;

    public TiendaService(ConexionBD bd, TiendaDAO tienda, ReglaAlcoholDAO alcohol, Permisos permisos,
                         BitacoraDAO bitacora, Clock reloj) {
        this.bd = bd;
        this.tienda = tienda;
        this.alcohol = alcohol;
        this.permisos = permisos;
        this.bitacora = bitacora;
        this.reloj = reloj;
    }

    public String nombre() {
        permisos.exigirJefe();
        return tienda.obtenerNombre().orElse(ConfiguracionService.NOMBRE_TIENDA_PREDETERMINADO);
    }

    public String cambiarNombre(String nombre) {
        String limpio = nombre == null ? "" : nombre.trim().replaceAll("\\s+", " ");
        if (limpio.isEmpty()) {
            throw new ValidacionException("Escribe el nombre de la tienda.");
        }
        if (limpio.length() > MAX_NOMBRE) {
            throw new ValidacionException("El nombre de la tienda puede tener hasta " + MAX_NOMBRE + " letras.");
        }
        return bd.enTransaccion(c -> {
            Usuario jefe = permisos.exigirJefe();
            String antes = tienda.obtenerNombre().orElse("");
            tienda.guardarNombre(limpio);
            bitacora.registrar(jefe.id(), Evento.CAMBIO_CONFIGURACION, "Nombre de la tienda: «" + antes + "» → «" + limpio + "»");
            return limpio;
        });
    }

    /** Deja en la bitácora qué jefe instaló la versión nueva. Se llama justo antes de cerrar OKZO para instalarla. */
    public void anotarActualizacion(String desde, String hasta) {
        bd.enTransaccion(c -> {
            Usuario jefe = permisos.exigirJefe();
            bitacora.registrar(jefe.id(), Evento.ACTUALIZACION, "OKZO " + desde + " → " + hasta);
            return null;
        });
    }

    public Horario horarioAlcohol() {
        permisos.exigirJefe();
        return alcohol.horario();
    }

    /**
     * ¿Inicio debe avisar que, con la 1.0.1, los cajeros recibieron los permisos por omisión? Solo en una tienda que
     * actualizó con cajeros registrados, hasta que el jefe lo revise.
     */
    public boolean hayQueRevisarPermisos() {
        return bd.enLectura(c -> {
            permisos.exigirJefe();
            return tienda.revisarPermisos();
        });
    }

    /** El jefe ya vio el aviso de permisos (fue a revisarlos o dijo «Entendido»). */
    public void permisosRevisados() {
        bd.enTransaccion(c -> {
            permisos.exigirJefe();
            tienda.permisosRevisados();
            return null;
        });
    }

    /** ¿El jefe ya confirmó el horario? Mientras no, Caja no vende alcohol. */
    public boolean horarioAlcoholConfirmado() {
        permisos.exigirJefe();
        return alcohol.horarioConfirmado();
    }

    /**
     * Horario permitido para vender alcohol. Si {@code fin} es antes que {@code inicio}, cruza la
     * medianoche (p. ej. 18:00 a 02:00).
     *
     * @param visto el horario que el jefe tenía en pantalla: si otro jefe lo cambió mientras tanto, no se
     *              guarda (su pantalla vieja podría devolver un límite que el otro ya corrigió)
     * @throws HorarioDesactualizadoException si el horario vigente ya no es {@code visto}
     */
    public Horario guardarHorarioAlcohol(Horario visto, LocalTime inicio, LocalTime fin) {
        // Se compara con la misma precisión que se guarda (minutos): 10:00:10 y 10:00:50 son la misma hora
        Horario nuevo = ReglaAlcoholService.validarHorario(inicio, fin);
        return bd.enTransaccion(c -> {
            Usuario jefe = permisos.exigirJefe();
            Horario antes = alcohol.horario();
            if (!antes.equals(visto)) {
                throw new HorarioDesactualizadoException(antes);
            }
            boolean confirmaba = !alcohol.horarioConfirmado();
            alcohol.guardarHorario(nuevo); // guardar también lo confirma
            bitacora.registrar(jefe.id(), Evento.CAMBIO_CONFIGURACION, (confirmaba
                    ? "Horario de alcohol confirmado: " : "Horario de alcohol: ")
                    + ReglaAlcoholService.descripcion(antes) + " → " + ReglaAlcoholService.descripcion(nuevo));
            return nuevo;
        });
    }

    /** El horario de alcohol cambió en otra ventana: trae el vigente para revisarlo. */
    public static class HorarioDesactualizadoException extends ValidacionException {

        private final transient Horario vigente;

        public HorarioDesactualizadoException(Horario vigente) {
            super("Mientras editabas, otro jefe cambió el horario de alcohol: ahora es "
                    + ReglaAlcoholService.descripcion(vigente) + ".");
            this.vigente = vigente;
        }

        public Horario vigente() {
            return vigente;
        }
    }

    /** Días de ley seca de hoy en adelante. */
    public List<DiaLeySeca> diasLeySeca() {
        permisos.exigirJefe();
        return alcohol.diasLeySeca(LocalDate.now(reloj));
    }

    /** Agrega un día sin venta de alcohol (o cambia su motivo). No se aceptan fechas pasadas. */
    public void agregarLeySeca(LocalDate fecha, String motivo) {
        if (fecha == null) {
            throw new ValidacionException("Elige la fecha del día de ley seca.");
        }
        String limpio = motivo == null ? "" : motivo.trim().replaceAll("\\s+", " ");
        if (limpio.length() > MAX_MOTIVO) {
            throw new ValidacionException("El motivo puede tener hasta " + MAX_MOTIVO + " letras.");
        }
        bd.enTransaccion(c -> {
            Usuario jefe = permisos.exigirJefe();
            if (fecha.isBefore(LocalDate.now(reloj))) {
                throw new ValidacionException("Esa fecha ya pasó. Elige hoy o un día próximo.");
            }
            alcohol.guardarLeySeca(fecha, limpio);
            bitacora.registrar(jefe.id(), Evento.CAMBIO_CONFIGURACION, "Ley seca agregada: " + fecha
                    + (limpio.isEmpty() ? "" : " (" + limpio + ")"));
            return null;
        });
    }

    /**
     * Quita el día de ley seca que el jefe confirmó. Si mientras tanto otro jefe lo cambió o lo volvió a registrar
     * (otra revisión, aunque tenga el mismo motivo), no se quita: lo confirmado ya no es lo que hay y Caja volvería
     * a vender alcohol ese día sin que nadie lo decidiera.
     *
     * @param visto el día como estaba en la lista al confirmar
     */
    public void quitarLeySeca(DiaLeySeca visto) {
        bd.enTransaccion(c -> {
            Usuario jefe = permisos.exigirJefe();
            LocalDate fecha = visto.fecha();
            DiaLeySeca vigente = alcohol.diasLeySeca(fecha).stream().filter(d -> d.fecha().equals(fecha)).findFirst()
                    .orElseThrow(() -> new ValidacionException("Ese día ya no estaba como ley seca: otro jefe ya lo quitó."));
            // Revisión y motivo: cualquiera que haya cambiado basta para no borrar lo que otro jefe dejó
            if (!vigente.revision().equals(visto.revision()) || !vigente.motivo().equals(visto.motivo())) {
                throw new ValidacionException("Mientras confirmabas, otro jefe cambió o volvió a registrar ese día"
                        + (vigente.motivo().isEmpty() ? "" : " (ahora: «" + vigente.motivo() + "»)")
                        + ". No se quitó: revisa la lista y quítalo otra vez si sigue haciendo falta.");
            }
            alcohol.quitarLeySeca(fecha);
            bitacora.registrar(jefe.id(), Evento.CAMBIO_CONFIGURACION, "Ley seca quitada: " + fecha);
            return null;
        });
    }
}
