package co.andina.siniestros.infrastructure.adapter.out.persistence;

import org.springframework.data.r2dbc.repository.Modifying;
import org.springframework.data.r2dbc.repository.Query;
import org.springframework.data.repository.reactive.ReactiveCrudRepository;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

import java.time.LocalDateTime;

public interface OrdenPagoR2dbcRepository extends ReactiveCrudRepository<OrdenPagoEntity, Long> {

    Mono<OrdenPagoEntity> findBySiniestroId(String siniestroId);

    @Query("""
            SELECT * FROM orden_pago
             WHERE estado = 'PENDIENTE' AND proximo_intento <= :ahora
             ORDER BY proximo_intento
             LIMIT :limite""")
    Flux<OrdenPagoEntity> buscarPendientes(LocalDateTime ahora, int limite);

    @Modifying
    @Query("""
            UPDATE orden_pago
               SET intentos = intentos + 1, proximo_intento = :proximo, version = version + 1, actualizado_en = :ahora
             WHERE id = :id AND version = :version AND estado = 'PENDIENTE'""")
    Mono<Long> reclamar(long id, long version, LocalDateTime proximo, LocalDateTime ahora);

    @Modifying
    @Query("""
            UPDATE orden_pago
               SET estado = :estado, orden_id_tesoreria = :ordenId, ultimo_error = :error, actualizado_en = :ahora
             WHERE id = :id""")
    Mono<Long> finalizar(long id, String estado, String ordenId, String error, LocalDateTime ahora);

    @Modifying
    @Query("""
            UPDATE orden_pago
               SET proximo_intento = :proximo, ultimo_error = :error, actualizado_en = :ahora
             WHERE id = :id""")
    Mono<Long> reprogramar(long id, LocalDateTime proximo, String error, LocalDateTime ahora);
}
