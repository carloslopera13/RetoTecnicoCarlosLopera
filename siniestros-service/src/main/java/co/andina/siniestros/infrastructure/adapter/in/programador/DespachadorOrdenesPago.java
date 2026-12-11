package co.andina.siniestros.infrastructure.adapter.in.programador;

import co.andina.siniestros.application.port.in.EnviarOrdenesPagoUseCase;
import co.andina.siniestros.infrastructure.config.DespachadorConfig;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Mono;

@Component
@ConditionalOnProperty(name = DespachadorConfig.PROPIEDAD_HABILITADO, havingValue = "true", matchIfMissing = true)
public class DespachadorOrdenesPago {

    private final EnviarOrdenesPagoUseCase enviarOrdenesPago;

    public DespachadorOrdenesPago(EnviarOrdenesPagoUseCase enviarOrdenesPago) {
        this.enviarOrdenesPago = enviarOrdenesPago;
    }

    @Scheduled(fixedDelayString = "${tesoreria.despachador.intervalo:2s}")
    public Mono<Void> despachar() {
        return enviarOrdenesPago.despacharPendientes();
    }
}
