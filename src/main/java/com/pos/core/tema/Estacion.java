package com.pos.core.tema;

import com.pos.core.tema.Opciones.ModoColor;

/**
 * Las cuatro estaciones de OKZO, cada una inspirada en un ocaso.
 *
 * <p>Es la única fuente de colores de la aplicación: {@link GestorTema} genera la hoja
 * de estilos a partir de aquí y {@link EscenaOcaso} dibuja el paisaje con los mismos valores.
 */
public enum Estacion implements Opcion {

    PRIMAVERA("Primavera", "Melocotón, rosa y lila", Ornamento.FLORES,
            new Paleta("#FFF7F4", "#FFFFFF", "#FCEBF0", "#3A2638", "#7A6276", "#F0D9E2",
                    "#C8466E", "#FFFFFF", "#467335",
                    "#C3AEE8", "#F9B4C3", "#FFE3C2", "#FFD58A", "#EDB3C6", "#CF93B9", "#A07FB3", "#3A2638",
                    "#FFFFFF", "#FFFFFF", "#C8466E"),
            new Paleta("#1E1620", "#2A1F2D", "#36283A", "#F7ECF1", "#C3AFC0", "#45334A",
                    "#F59AB3", "#3A1424", "#A6CF8C",
                    "#3B2A55", "#8A4E7A", "#E98A8E", "#FFC98A", "#5A3A5E", "#45304B", "#2C1F33", "#FFF4F7",
                    "#F9C6D6", "#FFFFFF", "#F59AB3")),

    VERANO("Verano", "Dorado, naranja y coral", Ornamento.MAR,
            new Paleta("#FFF9EE", "#FFFFFF", "#FFF0D9", "#3B2412", "#7D6249", "#F3E0C4",
                    "#F2994A", "#3B1C05", "#BC3451",
                    "#F58A8A", "#FFB45E", "#FFE89A", "#FFF3B8", "#F0A060", "#E37C67", "#D0606E", "#3B1C05",
                    "#FFFFFF", "#FFFFFF", "#B85A0F"),
            new Paleta("#1F1610", "#2C2017", "#3A2A1E", "#FBEFE2", "#CDB59D", "#4A3626",
                    "#FFB36B", "#3B1C05", "#FF8A9C",
                    "#2B1E4A", "#B4466A", "#FF9E57", "#FFE08A", "#7A3A55", "#4E2840", "#2E1828", "#FFF6EA",
                    "#FFFFFF", "#FFFFFF", "#FFB36B")),

    OTONO("Otoño", "Ámbar, terracota y vino", Ornamento.HOJAS,
            new Paleta("#FBF4EC", "#FFFFFF", "#F6E6D6", "#35201A", "#7A5D52", "#EBD7C6",
                    "#B04A2B", "#FFFFFF", "#7A3253",
                    "#E7A07A", "#F2B86A", "#FADCA0", "#FFE6A8", "#D08A4A", "#A9573A", "#74393A", "#35201A",
                    "#FFFFFF", "#FFFFFF", "#B04A2B"),
            new Paleta("#1D1412", "#2A1D19", "#382721", "#F6E9E1", "#C9AEA2", "#4A332B",
                    "#E8875F", "#2E120A", "#E29AB8",
                    "#2A1830", "#7A2F47", "#D9733F", "#FFCF7A", "#5A2E28", "#3E2120", "#241413", "#FFF1E8",
                    "#FFFFFF", "#FFFFFF", "#E8875F")),

    INVIERNO("Invierno", "Azul hielo, malva y durazno", Ornamento.NIEVE,
            new Paleta("#F5F7FC", "#FFFFFF", "#E9EEF8", "#1F2A44", "#5E6A85", "#D9E0EE",
                    "#4A66A8", "#FFFFFF", "#94527F",
                    "#B9D3EE", "#D3BFE6", "#F7C7B4", "#FFEBD9", "#EEF2FA", "#C9D4EA", "#9AAAD0", "#1F2A44",
                    "#7E8FBD", "#FFFFFF", "#4A66A8"),
            new Paleta("#141927", "#1E2537", "#283049", "#E9EEF8", "#A9B4CC", "#333D58",
                    "#9DB6EE", "#16203A", "#E1A6CF",
                    "#121A33", "#4B3F78", "#C98AA5", "#FFD9C2", "#3A4466", "#283150", "#1A2038", "#F2F5FF",
                    "#10162A", "#FFFFFF", "#9DB6EE"));

    /**
     * Colores de estado (mensajes de éxito, avisos como stock bajo, errores). Son iguales en
     * todas las estaciones para que siempre signifiquen lo mismo; solo cambian con el modo.
     * Contraste verificado ≥ 4.5:1 sobre la superficie de las 8 paletas (ver ContrasteTest).
     */
    public static ColoresEstado estados(ModoColor modo) {
        return modo == ModoColor.OSCURO
                ? new ColoresEstado("#86D9A8", "#F2C46D", "#FF8E80")
                : new ColoresEstado("#23774A", "#8A5A0F", "#B3261E");
    }

    /** Sombra de las capas modales: oscurece el fondo en claro y en oscuro (se usa con opacidad). */
    public static final String SOMBRA = "#07080D";

    /** Colores de estado en hexadecimal. */
    public record ColoresEstado(String exito, String aviso, String error) {
    }

    /** Detalle que distingue el paisaje de cada estación. */
    public enum Ornamento { FLORES, MAR, HOJAS, NIEVE }

    private final String etiqueta;
    private final String descripcion;
    private final Ornamento ornamento;
    private final Paleta claro;
    private final Paleta oscuro;

    Estacion(String etiqueta, String descripcion, Ornamento ornamento, Paleta claro, Paleta oscuro) {
        this.etiqueta = etiqueta;
        this.descripcion = descripcion;
        this.ornamento = ornamento;
        this.claro = claro;
        this.oscuro = oscuro;
    }

    @Override
    public String etiqueta() {
        return etiqueta;
    }

    public String descripcion() {
        return descripcion;
    }

    public Ornamento ornamento() {
        return ornamento;
    }

    public Paleta paleta(ModoColor modo) {
        return modo == ModoColor.OSCURO ? oscuro : claro;
    }
}
