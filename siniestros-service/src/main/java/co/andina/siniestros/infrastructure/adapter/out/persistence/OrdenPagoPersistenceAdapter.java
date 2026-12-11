package co.andina.siniestros.infrastructure.adapter.out.persistence;

import co.andina.siniestros.application.port.out.CifradorDatosSensibles;
import co.andina.siniestros.application.port.out.OrdenPagoRepositoryPort;
import co.andina.siniestros.domain.exception.SiniestroYaLiquidadoException;
import co.andina.siniestros.domain.model.Beneficiario;
import co.andina.siniestros.domain.model.CuentaBancaria;
import co.andina.siniestros.domain.model.EstadoPago;
import co.andina.siniestros.domain.model.OrdenPago;
import co.andina.siniestros.domain.model.OrdenPagoEnvio;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

import java.time.Clock;
import java.time.LocalDateTime;

@Component
public class OrdenPagoPersistenceAdapter implements OrdenPagoRepositoryPort {

    private static final int SIN_INTENTOS = 0;
    private static final long VERSION_INICIAL = 0L;
    private static final int LONGITUD_MAXIMA_ERROR = 200;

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

    @Override
    public Mono<OrdenPago> buscarPorSiniestro(String siniestroId) {
        return repositorio.findBySiniestroId(siniestroId).map(this::aDominio);
    }

    @Override
    public Flux<OrdenPagoEnvio> buscarPendientes(LocalDateTime ahora, int limite) {
        return repositorio.buscarPendientes(ahora, limite)
                .map(entidad -> new OrdenPagoEnvio(entidad.id(), aDominio(entidad), entidad.intentos(), entidad.version()));
    }

    @Override
    public Mono<Boolean> reclamar(OrdenPagoEnvio orden, LocalDateTime proximoIntento) {
        return repositorio.reclamar(orden.id(), orden.version(), proximoIntento, LocalDateTime.now(clock))
                .map(filas -> filas > 0);
    }

    @Override
    public Mono<Void> finalizar(long id, EstadoPago estado, String ordenIdTesoreria, String ultimoError) {
        return repositorio.finalizar(id, estado.name(), ordenIdTesoreria, recortar(ultimoError), LocalDateTime.now(clock))
                .then();
    }

    @Override
    public Mono<Void> reprogramar(long id, LocalDateTime proximoIntento, String ultimoError) {
        return repositorio.reprogramar(id, proximoIntento, recortar(ultimoError), LocalDateTime.now(clock)).then();
    }

    private static String recortar(String error) {
        return error == null || error.length() <= LONGITUD_MAXIMA_ERROR ? error : error.substring(0, LONGITUD_MAXIMA_ERROR);
    }

    private OrdenPago aDominio(OrdenPagoEntity entidad) {
        return new OrdenPago(entidad.siniestroId(), entidad.referenciaExterna(), entidad.valor(),
                new Beneficiario(entidad.beneficiarioTipoDocumento(), cifrador.descifrar(entidad.beneficiarioDocumentoCifrado()),
                        entidad.beneficiarioNombre()),
                new CuentaBancaria(entidad.cuentaBanco(), entidad.cuentaTipo(), cifrador.descifrar(entidad.cuentaNumeroCifrado())),
                EstadoPago.valueOf(entidad.estado()), entidad.ordenIdTesoreria());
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
