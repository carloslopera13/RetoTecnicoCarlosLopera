package co.andina.siniestros.infrastructure.adapter.out.persistence;

import org.springframework.data.repository.reactive.ReactiveCrudRepository;

public interface SiniestroR2dbcRepository extends ReactiveCrudRepository<SiniestroEntity, String> {
}
