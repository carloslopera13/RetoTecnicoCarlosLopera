package co.andina.siniestros.domain.model;

import java.time.Duration;

public record PoliticaEnvioPagos(int lote, Duration espaciado, int maxIntentos, Duration backoffInicial,
                                 Duration backoffMaximo, Duration plazoReclamo) {

    private static final int MAX_DUPLICACIONES = 30;

    public Duration esperaTras(int intento) {
        int duplicaciones = Math.min(Math.max(intento - 1, 0), MAX_DUPLICACIONES);
        Duration espera = backoffInicial.multipliedBy(1L << duplicaciones);
        return espera.compareTo(backoffMaximo) > 0 ? backoffMaximo : espera;
    }

    public Duration reclamoTras(int intento) {
        Duration espera = esperaTras(intento);
        return espera.compareTo(plazoReclamo) > 0 ? espera : plazoReclamo;
    }

    public boolean agotada(int intentosPrevios) {
        return intentosPrevios >= maxIntentos;
    }
}
