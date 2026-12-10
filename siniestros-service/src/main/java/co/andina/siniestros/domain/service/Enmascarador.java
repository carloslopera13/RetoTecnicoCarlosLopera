package co.andina.siniestros.domain.service;

public final class Enmascarador {

    private static final int DIGITOS_VISIBLES = 4;
    private static final char MASCARA = '*';

    private Enmascarador() {
    }

    public static String enmascarar(String valor) {
        int longitud = valor.length();
        if (longitud <= DIGITOS_VISIBLES) {
            return String.valueOf(MASCARA).repeat(longitud);
        }
        int ocultos = longitud - DIGITOS_VISIBLES;
        return String.valueOf(MASCARA).repeat(ocultos) + valor.substring(ocultos);
    }
}
