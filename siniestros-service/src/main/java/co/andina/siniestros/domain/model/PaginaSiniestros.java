package co.andina.siniestros.domain.model;

import java.time.LocalDate;
import java.util.List;

public record PaginaSiniestros(
        String polizaNumero,
        LocalDate desde,
        LocalDate hasta,
        int pagina,
        int tamano,
        boolean hayMas,
        List<SiniestroResumen> siniestros) {

    public PaginaSiniestros {
        siniestros = List.copyOf(siniestros);
    }

    public static PaginaSiniestros de(ConsultaSiniestros consulta, List<SiniestroResumen> filas) {
        boolean hayMas = filas.size() > consulta.tamano();
        List<SiniestroResumen> pagina = hayMas ? filas.subList(0, consulta.tamano()) : filas;
        return new PaginaSiniestros(consulta.polizaNumero(), consulta.desde(), consulta.hasta(),
                consulta.pagina(), consulta.tamano(), hayMas, pagina);
    }
}
