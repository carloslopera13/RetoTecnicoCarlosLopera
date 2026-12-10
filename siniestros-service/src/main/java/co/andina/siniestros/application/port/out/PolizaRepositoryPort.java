package co.andina.siniestros.application.port.out;

import co.andina.siniestros.domain.model.Poliza;
import reactor.core.publisher.Mono;

public interface PolizaRepositoryPort {

    Mono<Poliza> buscarPorNumero(String numero);

    Mono<Boolean> existe(String numero);
}
