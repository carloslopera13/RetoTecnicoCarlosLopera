package co.andina.siniestros.application.port.out;

import co.andina.siniestros.domain.model.SolicitudIdempotente;
import reactor.core.publisher.Mono;

public interface SolicitudIdempotenteRepositoryPort {

    Mono<SolicitudIdempotente> buscar(String requestId);

    Mono<Void> registrar(SolicitudIdempotente solicitud);
}
