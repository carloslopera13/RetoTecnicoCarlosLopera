package co.andina.siniestros.application.usecase;

import co.andina.siniestros.application.port.in.RegistrarSiniestroUseCase;
import co.andina.siniestros.application.port.out.PolizaRepositoryPort;
import co.andina.siniestros.application.port.out.SiniestroRepositoryPort;
import co.andina.siniestros.application.port.out.SolicitudIdempotenteRepositoryPort;
import co.andina.siniestros.application.port.out.TransaccionPort;
import co.andina.siniestros.application.port.out.VehiculoRepositoryPort;
import co.andina.siniestros.domain.exception.ClaveIdempotenciaEnUsoException;
import co.andina.siniestros.domain.exception.PolizaNoEncontradaException;
import co.andina.siniestros.domain.exception.SiniestroNoEncontradoException;
import co.andina.siniestros.domain.exception.SolicitudDuplicadaException;
import co.andina.siniestros.domain.exception.VehiculoNoAseguradoException;
import co.andina.siniestros.domain.model.AvisoSiniestro;
import co.andina.siniestros.domain.model.OperacionIdempotente;
import co.andina.siniestros.domain.model.Poliza;
import co.andina.siniestros.domain.model.Siniestro;
import co.andina.siniestros.domain.model.SolicitudIdempotente;
import reactor.core.publisher.Mono;

import java.time.Clock;
import java.time.LocalDate;

public class RegistrarSiniestroService implements RegistrarSiniestroUseCase {

    private final VehiculoRepositoryPort vehiculos;
    private final PolizaRepositoryPort polizas;
    private final SiniestroRepositoryPort siniestros;
    private final SolicitudIdempotenteRepositoryPort solicitudes;
    private final TransaccionPort transaccion;
    private final Clock clock;

    public RegistrarSiniestroService(VehiculoRepositoryPort vehiculos, PolizaRepositoryPort polizas,
                                     SiniestroRepositoryPort siniestros, SolicitudIdempotenteRepositoryPort solicitudes,
                                     TransaccionPort transaccion, Clock clock) {
        this.vehiculos = vehiculos;
        this.polizas = polizas;
        this.siniestros = siniestros;
        this.solicitudes = solicitudes;
        this.transaccion = transaccion;
        this.clock = clock;
    }

    @Override
    public Mono<Siniestro> registrar(String requestId, AvisoSiniestro aviso) {
        return solicitudes.buscar(requestId)
                .flatMap(this::reenvio)
                .switchIfEmpty(Mono.defer(() -> registrarNuevo(requestId, aviso)));
    }

    private Mono<Siniestro> registrarNuevo(String requestId, AvisoSiniestro aviso) {
        return transaccion.ejecutar(Mono.defer(() -> crearYGuardar(requestId, aviso)))
                .onErrorResume(SolicitudDuplicadaException.class, error -> solicitudes.buscar(requestId)
                        .switchIfEmpty(Mono.error(error))
                        .flatMap(this::reenvio));
    }

    private Mono<Siniestro> reenvio(SolicitudIdempotente previa) {
        if (!previa.esDe(OperacionIdempotente.AVISO)) {
            return Mono.error(new ClaveIdempotenciaEnUsoException());
        }
        return siniestros.buscarPorId(previa.siniestroId())
                .switchIfEmpty(Mono.error(() -> new SiniestroNoEncontradoException(previa.siniestroId())));
    }

    private Mono<Siniestro> crearYGuardar(String requestId, AvisoSiniestro aviso) {
        return Mono.fromSupplier(() -> LocalDate.now(clock))
                .map(hoy -> exigirFechaNoFutura(aviso, hoy))
                .flatMap(hoy -> buscarPolizaVigente(aviso)
                        .flatMap(poliza -> crearSiniestro(aviso, poliza, hoy)))
                .flatMap(siniestro -> solicitudes
                        .registrar(new SolicitudIdempotente(requestId, OperacionIdempotente.AVISO, siniestro.id()))
                        .then(Mono.defer(() -> siniestros.registrar(siniestro))));
    }

    private LocalDate exigirFechaNoFutura(AvisoSiniestro aviso, LocalDate hoy) {
        aviso.verificarFechaNoFutura(hoy);
        return hoy;
    }

    private Mono<Poliza> buscarPolizaVigente(AvisoSiniestro aviso) {
        return vehiculos.buscarPorPlaca(aviso.placa())
                .switchIfEmpty(Mono.error(() -> new VehiculoNoAseguradoException(aviso.placa())))
                .flatMap(vehiculo -> polizas.buscarPorNumero(vehiculo.polizaNumero())
                        .switchIfEmpty(Mono.error(() -> new PolizaNoEncontradaException(vehiculo.polizaNumero()))))
                .map(poliza -> exigirCobertura(poliza, aviso));
    }

    private Poliza exigirCobertura(Poliza poliza, AvisoSiniestro aviso) {
        poliza.verificarCobertura(aviso.fechaOcurrencia());
        return poliza;
    }

    private Mono<Siniestro> crearSiniestro(AvisoSiniestro aviso, Poliza poliza, LocalDate hoy) {
        return siniestros.siguienteConsecutivo()
                .map(consecutivo -> Siniestro.avisar(Siniestro.generarId(hoy, consecutivo), aviso, poliza.numero(), hoy));
    }
}
