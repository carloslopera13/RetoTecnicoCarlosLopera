package co.andina.siniestros.infrastructure.config;

import co.andina.siniestros.application.port.in.EnviarOrdenesPagoUseCase;
import co.andina.siniestros.application.port.out.OrdenPagoRepositoryPort;
import co.andina.siniestros.application.port.out.TesoreriaPort;
import co.andina.siniestros.application.usecase.EnviarOrdenesPagoService;
import co.andina.siniestros.infrastructure.adapter.out.tesoreria.ProveedorTokenTesoreria;
import co.andina.siniestros.infrastructure.adapter.out.tesoreria.TesoreriaClient;
import io.netty.channel.ChannelOption;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.client.reactive.ReactorClientHttpConnector;
import org.springframework.web.reactive.function.client.WebClient;
import reactor.netty.http.client.HttpClient;

import java.time.Clock;

@Configuration
@EnableConfigurationProperties(TesoreriaProperties.class)
public class TesoreriaConfig {

    public static WebClient crearWebClient(TesoreriaProperties propiedades) {
        HttpClient clienteHttp = HttpClient.create()
                .option(ChannelOption.CONNECT_TIMEOUT_MILLIS, Math.toIntExact(propiedades.timeoutConexion().toMillis()))
                .responseTimeout(propiedades.timeoutRespuesta())
                .followRedirect(false);
        return WebClient.builder()
                .baseUrl(propiedades.urlBase())
                .clientConnector(new ReactorClientHttpConnector(clienteHttp))
                .build();
    }

    @Bean
    public WebClient tesoreriaWebClient(TesoreriaProperties propiedades) {
        return crearWebClient(propiedades);
    }

    @Bean
    public ProveedorTokenTesoreria proveedorTokenTesoreria(WebClient tesoreriaWebClient, TesoreriaProperties propiedades,
                                                           Clock clock) {
        return new ProveedorTokenTesoreria(tesoreriaWebClient, propiedades, clock);
    }

    @Bean
    public TesoreriaPort tesoreriaPort(WebClient tesoreriaWebClient, ProveedorTokenTesoreria proveedorTokenTesoreria,
                                       TesoreriaProperties propiedades) {
        return new TesoreriaClient(tesoreriaWebClient, proveedorTokenTesoreria, propiedades);
    }

    @Bean
    public EnviarOrdenesPagoUseCase enviarOrdenesPagoUseCase(OrdenPagoRepositoryPort ordenes, TesoreriaPort tesoreria,
                                                             TesoreriaProperties propiedades, Clock clock) {
        return new EnviarOrdenesPagoService(ordenes, tesoreria, propiedades.despachador().aPolitica(), clock);
    }
}
