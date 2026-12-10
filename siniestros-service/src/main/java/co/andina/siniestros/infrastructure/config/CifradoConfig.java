package co.andina.siniestros.infrastructure.config;

import co.andina.siniestros.application.port.out.CifradorDatosSensibles;
import co.andina.siniestros.infrastructure.adapter.out.cifrado.CifradorAesGcm;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class CifradoConfig {

    @Bean
    public CifradorDatosSensibles cifradorDatosSensibles(@Value("${siniestros.cifrado.clave}") String claveBase64) {
        return new CifradorAesGcm(claveBase64);
    }
}
