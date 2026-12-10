package co.andina.siniestros.infrastructure.adapter.in.rest.dto;

import java.time.LocalDate;
import java.util.List;

public record PaginaSiniestrosResponse(
        String poliza,
        LocalDate desde,
        LocalDate hasta,
        int pagina,
        int tamano,
        boolean hayMas,
        List<SiniestroResumenResponse> siniestros) {
}
