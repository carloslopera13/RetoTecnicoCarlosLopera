package co.andina.siniestros.application.usecase;

import co.andina.siniestros.application.port.in.ConsultarSiniestrosPolizaUseCase;
import co.andina.siniestros.application.port.in.FiltroSiniestrosPoliza;
import co.andina.siniestros.application.port.out.PolizaRepositoryPort;
import co.andina.siniestros.application.port.out.SiniestroRepositoryPort;
import co.andina.siniestros.domain.exception.PolizaNoEncontradaException;
import co.andina.siniestros.domain.model.ConsultaSiniestros;
import co.andina.siniestros.domain.model.PaginaSiniestros;
import reactor.core.publisher.Mono;

import java.time.Clock;
import java.time.LocalDate;

public class ConsultarSiniestrosPolizaService implements ConsultarSiniestrosPolizaUseCase {

    private final PolizaRepositoryPort polizas;
    private final SiniestroRepositoryPort siniestros;
    private final Clock clock;

    public ConsultarSiniestrosPolizaService(PolizaRepositoryPort polizas, SiniestroRepositoryPort siniestros, Clock clock) {
        this.polizas = polizas;
        this.siniestros = siniestros;
        this.clock = clock;
    }

    @Override
    public Mono<PaginaSiniestros> consultar(FiltroSiniestrosPoliza filtro) {
        return Mono.fromSupplier(() -> resolverConsulta(filtro))
                .flatMap(consulta -> polizas.existe(consulta.polizaNumero())
                        .filter(Boolean::booleanValue)
                        .switchIfEmpty(Mono.error(() -> new PolizaNoEncontradaException(consulta.polizaNumero())))
                        .flatMap(existe -> siniestros.buscarPorPoliza(consulta).collectList())
                        .map(filas -> PaginaSiniestros.de(consulta, filas)));
    }

    private ConsultaSiniestros resolverConsulta(FiltroSiniestrosPoliza filtro) {
        return ConsultaSiniestros.resolver(filtro.polizaNumero(), filtro.desde(), filtro.hasta(),
                filtro.pagina(), filtro.tamano(), LocalDate.now(clock));
    }
}
