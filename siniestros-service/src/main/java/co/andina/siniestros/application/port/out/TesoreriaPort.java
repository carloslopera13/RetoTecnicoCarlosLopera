package co.andina.siniestros.application.port.out;

import reactor.core.publisher.Mono;

import java.util.List;

public interface TesoreriaPort {

    Mono<ResultadoEnvio> registrarOrden(SolicitudOrdenPago solicitud);

    Mono<List<OrdenTesoreria>> buscarPorReferencia(String referencia);
}
