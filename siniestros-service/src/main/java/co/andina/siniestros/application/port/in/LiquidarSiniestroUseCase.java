package co.andina.siniestros.application.port.in;

import co.andina.siniestros.domain.model.ResultadoLiquidacion;
import reactor.core.publisher.Mono;

public interface LiquidarSiniestroUseCase {

    Mono<ResultadoLiquidacion> liquidar(SolicitudLiquidacion solicitud);
}
