package co.andina.siniestros.domain.model;

import co.andina.siniestros.domain.exception.FechaOcurrenciaFuturaException;

import java.time.LocalDate;

public record AvisoSiniestro(
        String placa,
        LocalDate fechaOcurrencia,
        Cobertura coberturaReportada,
        long valorEstimadoReparacion,
        String descripcion) {

    public void verificarFechaNoFutura(LocalDate hoy) {
        if (fechaOcurrencia.isAfter(hoy)) {
            throw new FechaOcurrenciaFuturaException();
        }
    }
}
