package co.andina.siniestros.application.port.out;

import co.andina.siniestros.domain.model.ConsultaSiniestros;
import co.andina.siniestros.domain.model.Liquidacion;
import co.andina.siniestros.domain.model.Siniestro;
import co.andina.siniestros.domain.model.SiniestroResumen;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

public interface SiniestroRepositoryPort {

    Mono<Long> siguienteConsecutivo();

    Mono<Siniestro> registrar(Siniestro siniestro);

    Mono<Siniestro> buscarPorId(String id);

    Mono<Boolean> marcarLiquidado(String id, Liquidacion liquidacion);

    Flux<SiniestroResumen> buscarPorPoliza(ConsultaSiniestros consulta);
}
