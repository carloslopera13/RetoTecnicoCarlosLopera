package co.andina.siniestros.application.usecase;

import co.andina.siniestros.application.port.in.LiquidarSiniestroUseCase;
import co.andina.siniestros.application.port.in.SolicitudLiquidacion;
import co.andina.siniestros.application.port.out.OrdenPagoRepositoryPort;
import co.andina.siniestros.application.port.out.PolizaRepositoryPort;
import co.andina.siniestros.application.port.out.SiniestroRepositoryPort;
import co.andina.siniestros.application.port.out.SolicitudIdempotenteRepositoryPort;
import co.andina.siniestros.application.port.out.TransaccionPort;
import co.andina.siniestros.application.port.out.VehiculoRepositoryPort;
import co.andina.siniestros.domain.exception.ClaveIdempotenciaEnUsoException;
import co.andina.siniestros.domain.exception.PolizaNoEncontradaException;
import co.andina.siniestros.domain.exception.SiniestroNoEncontradoException;
import co.andina.siniestros.domain.exception.SiniestroYaLiquidadoException;
import co.andina.siniestros.domain.exception.SolicitudDuplicadaException;
import co.andina.siniestros.domain.exception.VehiculoNoAseguradoException;
import co.andina.siniestros.domain.model.EstadoPago;
import co.andina.siniestros.domain.model.Liquidacion;
import co.andina.siniestros.domain.model.OperacionIdempotente;
import co.andina.siniestros.domain.model.OrdenPago;
import co.andina.siniestros.domain.model.Poliza;
import co.andina.siniestros.domain.model.ResultadoLiquidacion;
import co.andina.siniestros.domain.model.Siniestro;
import co.andina.siniestros.domain.model.SolicitudIdempotente;
import co.andina.siniestros.domain.model.Vehiculo;
import co.andina.siniestros.domain.service.CalculadoraLiquidacion;
import reactor.core.publisher.Mono;

public class LiquidarSiniestroService implements LiquidarSiniestroUseCase {

    private final SiniestroRepositoryPort siniestros;
    private final VehiculoRepositoryPort vehiculos;
    private final PolizaRepositoryPort polizas;
    private final OrdenPagoRepositoryPort ordenesPago;
    private final SolicitudIdempotenteRepositoryPort solicitudes;
    private final TransaccionPort transaccion;

    public LiquidarSiniestroService(SiniestroRepositoryPort siniestros, VehiculoRepositoryPort vehiculos,
                                    PolizaRepositoryPort polizas, OrdenPagoRepositoryPort ordenesPago,
                                    SolicitudIdempotenteRepositoryPort solicitudes, TransaccionPort transaccion) {
        this.siniestros = siniestros;
        this.vehiculos = vehiculos;
        this.polizas = polizas;
        this.ordenesPago = ordenesPago;
        this.solicitudes = solicitudes;
        this.transaccion = transaccion;
    }

    @Override
    public Mono<ResultadoLiquidacion> liquidar(SolicitudLiquidacion solicitud) {
        return solicitudes.buscar(solicitud.requestId())
                .flatMap(previa -> reenvio(previa, solicitud))
                .switchIfEmpty(Mono.defer(() -> liquidarNueva(solicitud)));
    }

    private Mono<ResultadoLiquidacion> liquidarNueva(SolicitudLiquidacion solicitud) {
        return transaccion.ejecutar(Mono.defer(() -> registrarClave(solicitud).then(Mono.defer(() -> procesar(solicitud)))))
                .onErrorResume(SolicitudDuplicadaException.class, error -> solicitudes.buscar(solicitud.requestId())
                        .switchIfEmpty(Mono.error(error))
                        .flatMap(previa -> reenvio(previa, solicitud)));
    }

    private Mono<Void> registrarClave(SolicitudLiquidacion solicitud) {
        return solicitudes.registrar(new SolicitudIdempotente(solicitud.requestId(), OperacionIdempotente.LIQUIDACION,
                solicitud.siniestroId()));
    }

    private Mono<ResultadoLiquidacion> reenvio(SolicitudIdempotente previa, SolicitudLiquidacion solicitud) {
        if (!previa.correspondeA(OperacionIdempotente.LIQUIDACION, solicitud.siniestroId())) {
            return Mono.error(new ClaveIdempotenciaEnUsoException());
        }
        return siniestros.buscarPorId(solicitud.siniestroId())
                .switchIfEmpty(Mono.error(() -> new SiniestroNoEncontradoException(solicitud.siniestroId())))
                .flatMap(siniestro -> reconstruir(siniestro, solicitud));
    }

    private Mono<ResultadoLiquidacion> reconstruir(Siniestro siniestro, SolicitudLiquidacion solicitud) {
        Liquidacion liquidacion = siniestro.liquidacion();
        return ordenesPago.buscarPorSiniestro(siniestro.id())
                .map(orden -> new ResultadoLiquidacion(siniestro.id(), liquidacion, orden.estado(),
                        orden.ordenIdTesoreria(), orden.beneficiario(), orden.cuenta()))
                .defaultIfEmpty(resultado(solicitud, liquidacion, EstadoPago.NO_APLICA));
    }

    private Mono<ResultadoLiquidacion> procesar(SolicitudLiquidacion solicitud) {
        return siniestros.buscarPorId(solicitud.siniestroId())
                .switchIfEmpty(Mono.error(() -> new SiniestroNoEncontradoException(solicitud.siniestroId())))
                .map(this::exigirLiquidable)
                .flatMap(siniestro -> calcular(siniestro, solicitud)
                        .flatMap(liquidacion -> marcarLiquidado(siniestro, liquidacion))
                        .flatMap(liquidacion -> registrarPago(solicitud, liquidacion)));
    }

    private Siniestro exigirLiquidable(Siniestro siniestro) {
        siniestro.verificarLiquidable();
        return siniestro;
    }

    private Mono<Liquidacion> calcular(Siniestro siniestro, SolicitudLiquidacion solicitud) {
        return buscarVehiculo(siniestro)
                .flatMap(vehiculo -> buscarPoliza(siniestro)
                        .map(poliza -> evaluar(siniestro, vehiculo, poliza, solicitud)));
    }

    private Mono<Vehiculo> buscarVehiculo(Siniestro siniestro) {
        return vehiculos.buscarPorPlaca(siniestro.placa())
                .switchIfEmpty(Mono.error(() -> new VehiculoNoAseguradoException(siniestro.placa())));
    }

    private Mono<Poliza> buscarPoliza(Siniestro siniestro) {
        return polizas.buscarPorNumero(siniestro.polizaNumero())
                .switchIfEmpty(Mono.error(() -> new PolizaNoEncontradaException(siniestro.polizaNumero())));
    }

    private Liquidacion evaluar(Siniestro siniestro, Vehiculo vehiculo, Poliza poliza, SolicitudLiquidacion solicitud) {
        poliza.verificarCobertura(siniestro.fechaOcurrencia());
        Liquidacion liquidacion = CalculadoraLiquidacion.calcular(vehiculo.valorComercial(), siniestro.valorEstimadoReparacion());
        poliza.verificarBeneficiario(liquidacion.coberturaAplicada(), solicitud.beneficiario());
        return liquidacion;
    }

    private Mono<Liquidacion> marcarLiquidado(Siniestro siniestro, Liquidacion liquidacion) {
        return siniestros.marcarLiquidado(siniestro.id(), liquidacion)
                .filter(Boolean::booleanValue)
                .switchIfEmpty(Mono.error(() -> new SiniestroYaLiquidadoException(siniestro.id())))
                .thenReturn(liquidacion);
    }

    private Mono<ResultadoLiquidacion> registrarPago(SolicitudLiquidacion solicitud, Liquidacion liquidacion) {
        if (!liquidacion.generaPago()) {
            return Mono.just(resultado(solicitud, liquidacion, EstadoPago.NO_APLICA));
        }
        OrdenPago orden = OrdenPago.pendiente(solicitud.siniestroId(), liquidacion.valorAPagar(),
                solicitud.beneficiario(), solicitud.cuenta());
        return ordenesPago.registrar(orden)
                .map(registrada -> resultado(solicitud, liquidacion, registrada.estado()));
    }

    private ResultadoLiquidacion resultado(SolicitudLiquidacion solicitud, Liquidacion liquidacion, EstadoPago estadoPago) {
        return new ResultadoLiquidacion(solicitud.siniestroId(), liquidacion, estadoPago, null,
                solicitud.beneficiario(), solicitud.cuenta());
    }
}
