package co.andina.siniestros.infrastructure.config;

import co.andina.siniestros.application.port.in.ConsultarSiniestrosPolizaUseCase;
import co.andina.siniestros.application.port.in.LiquidarSiniestroUseCase;
import co.andina.siniestros.application.port.in.RegistrarSiniestroUseCase;
import co.andina.siniestros.application.port.out.OrdenPagoRepositoryPort;
import co.andina.siniestros.application.port.out.PolizaRepositoryPort;
import co.andina.siniestros.application.port.out.SiniestroRepositoryPort;
import co.andina.siniestros.application.port.out.SolicitudIdempotenteRepositoryPort;
import co.andina.siniestros.application.port.out.TransaccionPort;
import co.andina.siniestros.application.port.out.VehiculoRepositoryPort;
import co.andina.siniestros.application.usecase.ConsultarSiniestrosPolizaService;
import co.andina.siniestros.application.usecase.LiquidarSiniestroService;
import co.andina.siniestros.application.usecase.RegistrarSiniestroService;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.Clock;

@Configuration
public class CasosDeUsoConfig {

    @Bean
    public RegistrarSiniestroUseCase registrarSiniestroUseCase(VehiculoRepositoryPort vehiculos, PolizaRepositoryPort polizas,
                                                               SiniestroRepositoryPort siniestros,
                                                               SolicitudIdempotenteRepositoryPort solicitudes,
                                                               TransaccionPort transaccion, Clock clock) {
        return new RegistrarSiniestroService(vehiculos, polizas, siniestros, solicitudes, transaccion, clock);
    }

    @Bean
    public LiquidarSiniestroUseCase liquidarSiniestroUseCase(SiniestroRepositoryPort siniestros, VehiculoRepositoryPort vehiculos,
                                                             PolizaRepositoryPort polizas, OrdenPagoRepositoryPort ordenesPago,
                                                             SolicitudIdempotenteRepositoryPort solicitudes,
                                                             TransaccionPort transaccion) {
        return new LiquidarSiniestroService(siniestros, vehiculos, polizas, ordenesPago, solicitudes, transaccion);
    }

    @Bean
    public ConsultarSiniestrosPolizaUseCase consultarSiniestrosPolizaUseCase(PolizaRepositoryPort polizas,
                                                                             SiniestroRepositoryPort siniestros, Clock clock) {
        return new ConsultarSiniestrosPolizaService(polizas, siniestros, clock);
    }
}
