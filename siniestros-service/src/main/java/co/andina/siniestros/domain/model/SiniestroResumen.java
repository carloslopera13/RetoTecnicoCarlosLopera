package co.andina.siniestros.domain.model;

import java.time.LocalDate;

public record SiniestroResumen(
        String id,
        String placa,
        LocalDate fechaOcurrencia,
        Cobertura coberturaReportada,
        Cobertura coberturaAplicada,
        Long valorAPagar,
        EstadoSiniestro estado) {

    public Cobertura cobertura() {
        return coberturaAplicada != null ? coberturaAplicada : coberturaReportada;
    }
}
