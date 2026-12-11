package co.andina.tesoreria.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.time.Duration;

@ConfigurationProperties("simulador")
public record SimuladorProperties(
        String clientId,
        String clientSecret,
        Duration tokenTtl,
        Duration latencia,
        Duration espera504,
        Duration retrasoRegistroTras504,
        int limitePorSegundo) {

    @Override
    public String toString() {
        return "SimuladorProperties[clientId=" + clientId + ", tokenTtl=" + tokenTtl + ", latencia=" + latencia
                + ", espera504=" + espera504 + ", retrasoRegistroTras504=" + retrasoRegistroTras504
                + ", limitePorSegundo=" + limitePorSegundo + "]";
    }
}
