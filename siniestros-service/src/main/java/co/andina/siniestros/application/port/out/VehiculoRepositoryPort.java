package co.andina.siniestros.application.port.out;

import co.andina.siniestros.domain.model.Vehiculo;
import reactor.core.publisher.Mono;

public interface VehiculoRepositoryPort {

    Mono<Vehiculo> buscarPorPlaca(String placa);
}
