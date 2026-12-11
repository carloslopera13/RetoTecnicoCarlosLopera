package co.andina.siniestros.infrastructure.config;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;

@Configuration
@EnableScheduling
@ConditionalOnProperty(name = DespachadorConfig.PROPIEDAD_HABILITADO, havingValue = "true", matchIfMissing = true)
public class DespachadorConfig {

    public static final String PROPIEDAD_HABILITADO = "tesoreria.despachador.habilitado";
}
