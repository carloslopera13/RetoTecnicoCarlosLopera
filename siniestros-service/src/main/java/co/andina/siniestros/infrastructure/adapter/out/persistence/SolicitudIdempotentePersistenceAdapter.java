package co.andina.siniestros.infrastructure.adapter.out.persistence;

import co.andina.siniestros.application.port.out.SolicitudIdempotenteRepositoryPort;
import co.andina.siniestros.domain.exception.SolicitudDuplicadaException;
import co.andina.siniestros.domain.model.OperacionIdempotente;
import co.andina.siniestros.domain.model.SolicitudIdempotente;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.r2dbc.core.DatabaseClient;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Mono;

import java.time.Clock;
import java.time.LocalDateTime;

@Component
public class SolicitudIdempotentePersistenceAdapter implements SolicitudIdempotenteRepositoryPort {

    static final String SQL_BUSCAR = "SELECT request_id, operacion, siniestro_id FROM solicitud_idempotente WHERE request_id = :requestId";

    static final String SQL_INSERTAR = """
            INSERT INTO solicitud_idempotente (request_id, operacion, siniestro_id, creado_en)
            VALUES (:requestId, :operacion, :siniestroId, :creadoEn)""";

    private final DatabaseClient clienteBd;
    private final Clock clock;

    public SolicitudIdempotentePersistenceAdapter(DatabaseClient clienteBd, Clock clock) {
        this.clienteBd = clienteBd;
        this.clock = clock;
    }

    @Override
    public Mono<SolicitudIdempotente> buscar(String requestId) {
        return clienteBd.sql(SQL_BUSCAR)
                .bind("requestId", requestId)
                .map(fila -> new SolicitudIdempotente(fila.get("request_id", String.class),
                        OperacionIdempotente.valueOf(fila.get("operacion", String.class)),
                        fila.get("siniestro_id", String.class)))
                .one();
    }

    @Override
    public Mono<Void> registrar(SolicitudIdempotente solicitud) {
        return clienteBd.sql(SQL_INSERTAR)
                .bind("requestId", solicitud.requestId())
                .bind("operacion", solicitud.operacion().name())
                .bind("siniestroId", solicitud.siniestroId())
                .bind("creadoEn", LocalDateTime.now(clock))
                .fetch()
                .rowsUpdated()
                .then()
                .onErrorMap(DataIntegrityViolationException.class, error -> new SolicitudDuplicadaException());
    }
}
