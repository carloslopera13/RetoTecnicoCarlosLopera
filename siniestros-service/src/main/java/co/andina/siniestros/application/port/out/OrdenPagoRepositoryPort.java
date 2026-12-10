package co.andina.siniestros.application.port.out;

import co.andina.siniestros.domain.model.OrdenPago;
import reactor.core.publisher.Mono;

public interface OrdenPagoRepositoryPort {

    Mono<OrdenPago> registrar(OrdenPago ordenPago);
}
