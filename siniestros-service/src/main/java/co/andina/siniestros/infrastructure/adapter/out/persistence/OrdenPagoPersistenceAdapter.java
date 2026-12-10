package co.andina.siniestros.infrastructure.adapter.out.persistence;

import co.andina.siniestros.application.port.out.CifradorDatosSensibles;
import co.andina.siniestros.application.port.out.OrdenPagoRepositoryPort;
import co.andina.siniestros.domain.exception.SiniestroYaLiquidadoException;
import co.andina.siniestros.domain.model.OrdenPago;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Mono;

import java.time.Clock;
import java.time.LocalDateTime;

@Component
public class OrdenPagoPersistenceAdapter implements OrdenPagoRepositoryPort {

    private static final int SIN_INTENTOS = 0;
    private static final long VERSION_INICIAL = 0L;

    private final OrdenPagoR2dbcRepository repositorio;
    private final CifradorDatosSensibles cifrador;
    private final Clock clock;

    public OrdenPagoPersistenceAdapter(OrdenPagoR2dbcRepository repositorio, CifradorDatosSensibles cifrador, Clock clock) {
        this.repositorio = repositorio;
        this.cifrador = cifrador;
        this.clock = clock;
    }

    @Override
    public Mono<OrdenPago> registrar(OrdenPago ordenPago) {
        return Mono.fromSupplier(() -> aEntidadNueva(ordenPago))
                .flatMap(repositorio::save)
                .thenReturn(ordenPago)
                .onErrorMap(DataIntegrityViolationException.class,
                        error -> new SiniestroYaLiquidadoException(ordenPago.siniestroId()));
    }

    private OrdenPagoEntity aEntidadNueva(OrdenPago orden) {
        LocalDateTime ahora = LocalDateTime.now(clock);
        return new OrdenPagoEntity(null, orden.siniestroId(), orden.referenciaExterna(), orden.valor(),
                orden.beneficiario().tipoDocumento(), cifrador.cifrar(orden.beneficiario().numeroDocumento()),
                orden.beneficiario().nombre(), orden.cuenta().banco(), orden.cuenta().tipo(),
                cifrador.cifrar(orden.cuenta().numero()), orden.estado().name(), null, SIN_INTENTOS, ahora, null,
                VERSION_INICIAL, ahora, ahora);
    }
}
