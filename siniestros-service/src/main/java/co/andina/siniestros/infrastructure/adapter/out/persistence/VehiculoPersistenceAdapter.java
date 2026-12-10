package co.andina.siniestros.infrastructure.adapter.out.persistence;

import co.andina.siniestros.application.port.out.VehiculoRepositoryPort;
import co.andina.siniestros.domain.model.Vehiculo;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Mono;

@Component
public class VehiculoPersistenceAdapter implements VehiculoRepositoryPort {

    private final VehiculoR2dbcRepository repositorio;

    public VehiculoPersistenceAdapter(VehiculoR2dbcRepository repositorio) {
        this.repositorio = repositorio;
    }

    @Override
    public Mono<Vehiculo> buscarPorPlaca(String placa) {
        return repositorio.findById(placa).map(PersistenciaMapper::aDominio);
    }
}
