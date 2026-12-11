package co.andina.siniestros.infrastructure.adapter.in.rest;

import co.andina.siniestros.application.port.in.LiquidarSiniestroUseCase;
import co.andina.siniestros.application.port.in.RegistrarSiniestroUseCase;
import co.andina.siniestros.infrastructure.adapter.in.rest.dto.AvisoSiniestroRequest;
import co.andina.siniestros.infrastructure.adapter.in.rest.dto.LiquidacionRequest;
import co.andina.siniestros.infrastructure.adapter.in.rest.dto.LiquidacionResponse;
import co.andina.siniestros.infrastructure.adapter.in.rest.dto.SiniestroRegistradoResponse;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Pattern;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import reactor.core.publisher.Mono;

@RestController
@RequestMapping("/siniestros")
public class SiniestroController {

    static final String CABECERA_REQUEST_ID = "X-Request-Id";
    private static final String PATRON_REQUEST_ID = "^[A-Za-z0-9-]{1,64}$";

    private final RegistrarSiniestroUseCase registrarSiniestro;
    private final LiquidarSiniestroUseCase liquidarSiniestro;

    public SiniestroController(RegistrarSiniestroUseCase registrarSiniestro, LiquidarSiniestroUseCase liquidarSiniestro) {
        this.registrarSiniestro = registrarSiniestro;
        this.liquidarSiniestro = liquidarSiniestro;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public Mono<SiniestroRegistradoResponse> registrar(
            @RequestHeader(CABECERA_REQUEST_ID) @Pattern(regexp = PATRON_REQUEST_ID) String requestId,
            @Valid @RequestBody AvisoSiniestroRequest request) {
        return registrarSiniestro.registrar(requestId, SiniestroRestMapper.aAviso(request))
                .map(SiniestroRestMapper::aRegistrado);
    }

    @PostMapping("/{id}/liquidacion")
    public Mono<LiquidacionResponse> liquidar(
            @RequestHeader(CABECERA_REQUEST_ID) @Pattern(regexp = PATRON_REQUEST_ID) String requestId,
            @PathVariable @Pattern(regexp = "^S-[0-9]{2}-[0-9]{4,10}$") String id,
            @Valid @RequestBody LiquidacionRequest request) {
        return liquidarSiniestro.liquidar(SiniestroRestMapper.aSolicitud(requestId, id, request))
                .map(SiniestroRestMapper::aLiquidacion);
    }
}
