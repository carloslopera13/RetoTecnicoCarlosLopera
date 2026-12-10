package co.andina.siniestros.infrastructure.adapter.out.persistence;

import org.springframework.data.repository.reactive.ReactiveCrudRepository;

public interface VehiculoR2dbcRepository extends ReactiveCrudRepository<VehiculoEntity, String> {
}
