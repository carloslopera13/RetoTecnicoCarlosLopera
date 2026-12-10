package co.andina.siniestros.application.port.in;

import java.time.LocalDate;

public record FiltroSiniestrosPoliza(String polizaNumero, LocalDate desde, LocalDate hasta, Integer pagina, Integer tamano) {
}
