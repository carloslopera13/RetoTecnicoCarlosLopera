package co.andina.siniestros.infrastructure.adapter.out.persistence;

import org.springframework.data.repository.reactive.ReactiveCrudRepository;

public interface PolizaR2dbcRepository extends ReactiveCrudRepository<PolizaEntity, String> {
}
