package co.andina.siniestros.infrastructure.adapter.in.rest;

import co.andina.siniestros.application.port.in.ConsultarSiniestrosPolizaUseCase;
import co.andina.siniestros.application.port.in.FiltroSiniestrosPoliza;
import co.andina.siniestros.infrastructure.adapter.in.rest.dto.PaginaSiniestrosResponse;
import jakarta.validation.constraints.Pattern;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import reactor.core.publisher.Mono;

import java.time.LocalDate;

@RestController
public class PolizaSiniestrosController {

    private final ConsultarSiniestrosPolizaUseCase consultarSiniestros;

    public PolizaSiniestrosController(ConsultarSiniestrosPolizaUseCase consultarSiniestros) {
        this.consultarSiniestros = consultarSiniestros;
    }

    @GetMapping("/polizas/{numero}/siniestros")
    public Mono<PaginaSiniestrosResponse> consultar(
            @PathVariable @Pattern(regexp = "^[A-Z0-9-]{1,20}$") String numero,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate desde,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate hasta,
            @RequestParam(required = false) Integer pagina,
            @RequestParam(required = false) Integer tamano) {
        return consultarSiniestros.consultar(new FiltroSiniestrosPoliza(numero, desde, hasta, pagina, tamano))
                .map(SiniestroRestMapper::aPagina);
    }
}
