package co.andina.siniestros.infrastructure.adapter.out.persistence;

import co.andina.siniestros.application.port.out.PolizaRepositoryPort;
import co.andina.siniestros.domain.model.Poliza;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Mono;

@Component
public class PolizaPersistenceAdapter implements PolizaRepositoryPort {

    private final PolizaR2dbcRepository repositorio;

    public PolizaPersistenceAdapter(PolizaR2dbcRepository repositorio) {
        this.repositorio = repositorio;
    }

    @Override
    public Mono<Poliza> buscarPorNumero(String numero) {
        return repositorio.findById(numero).map(PersistenciaMapper::aDominio);
    }

    @Override
    public Mono<Boolean> existe(String numero) {
        return repositorio.existsById(numero);
    }
}
