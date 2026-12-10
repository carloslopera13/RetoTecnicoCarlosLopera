package co.andina.siniestros.application.usecase;

import co.andina.siniestros.application.port.in.RegistrarSiniestroUseCase;
import co.andina.siniestros.application.port.out.PolizaRepositoryPort;
import co.andina.siniestros.application.port.out.SiniestroRepositoryPort;
import co.andina.siniestros.application.port.out.VehiculoRepositoryPort;
import co.andina.siniestros.domain.exception.PolizaNoEncontradaException;
import co.andina.siniestros.domain.exception.VehiculoNoAseguradoException;
import co.andina.siniestros.domain.model.AvisoSiniestro;
import co.andina.siniestros.domain.model.Poliza;
import co.andina.siniestros.domain.model.Siniestro;
import reactor.core.publisher.Mono;

import java.time.Clock;
import java.time.LocalDate;

public class RegistrarSiniestroService implements RegistrarSiniestroUseCase {

    private final VehiculoRepositoryPort vehiculos;
    private final PolizaRepositoryPort polizas;
    private final SiniestroRepositoryPort siniestros;
    private final Clock clock;

    public RegistrarSiniestroService(VehiculoRepositoryPort vehiculos, PolizaRepositoryPort polizas,
                                     SiniestroRepositoryPort siniestros, Clock clock) {
        this.vehiculos = vehiculos;
        this.polizas = polizas;
        this.siniestros = siniestros;
        this.clock = clock;
    }

    @Override
    public Mono<Siniestro> registrar(AvisoSiniestro aviso) {
        return Mono.fromSupplier(() -> LocalDate.now(clock))
                .map(hoy -> exigirFechaNoFutura(aviso, hoy))
                .flatMap(hoy -> buscarPolizaVigente(aviso)
                        .flatMap(poliza -> crearSiniestro(aviso, poliza, hoy)))
                .flatMap(siniestros::registrar);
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
