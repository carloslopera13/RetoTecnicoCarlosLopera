package co.andina.siniestros.infrastructure.adapter.out.persistence;

import org.springframework.data.repository.reactive.ReactiveCrudRepository;

public interface OrdenPagoR2dbcRepository extends ReactiveCrudRepository<OrdenPagoEntity, Long> {
}
