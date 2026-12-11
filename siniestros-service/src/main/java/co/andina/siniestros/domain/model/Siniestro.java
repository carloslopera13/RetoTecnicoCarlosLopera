package co.andina.siniestros.domain.model;

import co.andina.siniestros.domain.exception.SiniestroYaLiquidadoException;

import java.time.LocalDate;

public record Siniestro(
        String id,
        String placa,
        String polizaNumero,
        LocalDate fechaOcurrencia,
        LocalDate fechaAviso,
        Cobertura coberturaReportada,
        long valorEstimadoReparacion,
        String descripcion,
        EstadoSiniestro estado,
        Cobertura coberturaAplicada,
        Long deducible,
        Long valorAPagar) {

    private static final String FORMATO_ID = "S-%02d-%04d";
    private static final int CENTENA = 100;

    public static String generarId(LocalDate fechaAviso, long consecutivo) {
        return String.format(FORMATO_ID, fechaAviso.getYear() % CENTENA, consecutivo);
    }

    public static Siniestro avisar(String id, AvisoSiniestro aviso, String polizaNumero, LocalDate fechaAviso) {
        return new Siniestro(id, aviso.placa(), polizaNumero, aviso.fechaOcurrencia(), fechaAviso,
                aviso.coberturaReportada(), aviso.valorEstimadoReparacion(), aviso.descripcion(),
                EstadoSiniestro.avisado, null, null, null);
    }

    public Liquidacion liquidacion() {
        return new Liquidacion(coberturaAplicada, deducible, valorAPagar);
    }

    public void verificarLiquidable() {
        if (estado != EstadoSiniestro.avisado) {
            throw new SiniestroYaLiquidadoException(id);
        }
    }
}
