package co.andina.siniestros.application.port.in;

import co.andina.siniestros.domain.model.PaginaSiniestros;
import reactor.core.publisher.Mono;

public interface ConsultarSiniestrosPolizaUseCase {

    Mono<PaginaSiniestros> consultar(FiltroSiniestrosPoliza filtro);
}
