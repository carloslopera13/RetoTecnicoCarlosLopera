package co.andina.siniestros.infrastructure.adapter.in.rest.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;

public record AvisoSiniestroRequest(
        @NotNull @Pattern(regexp = "^[A-Z]{3}[0-9]{2}[0-9A-Z]$") String placa,
        @NotNull LocalDate fechaOcurrencia,
        @NotNull @Pattern(regexp = "^(PPD|PTD)$") String coberturaReportada,
        @NotNull @Positive @Max(VALOR_MAXIMO_REPARACION) Long valorEstimadoReparacion,
        @NotBlank @Size(max = 1000) String descripcion) {

    public static final long VALOR_MAXIMO_REPARACION = 1_000_000_000_000L;
}
