package co.andina.siniestros.application.port.in;

import co.andina.siniestros.domain.model.AvisoSiniestro;
import co.andina.siniestros.domain.model.Siniestro;
import reactor.core.publisher.Mono;

public interface RegistrarSiniestroUseCase {

    Mono<Siniestro> registrar(String requestId, AvisoSiniestro aviso);
}
