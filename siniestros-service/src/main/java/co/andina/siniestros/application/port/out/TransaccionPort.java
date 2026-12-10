package co.andina.siniestros.application.port.out;

import reactor.core.publisher.Mono;

public interface TransaccionPort {

    <T> Mono<T> ejecutar(Mono<T> operacion);
}
