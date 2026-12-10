package co.andina.siniestros.integracion;

import co.andina.siniestros.SiniestrosApplication;
import org.junit.jupiter.api.Test;
import org.springframework.boot.WebApplicationType;
import org.springframework.boot.builder.SpringApplicationBuilder;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

class ArranqueSinClaveTest {

    @Test
    void debeImpedirElArranque_cuandoNoHayPerfilNiClaveDeCifrado() {
        assumeTrue(System.getenv("SINIESTROS_CLAVE_CIFRADO") == null);
        var aplicacion = new SpringApplicationBuilder(SiniestrosApplication.class)
                .web(WebApplicationType.NONE)
                .properties("spring.r2dbc.url=r2dbc:h2:mem:///arranque-sin-clave", "spring.sql.init.mode=never");

        var resultado = catchThrowable(() -> aplicacion.run());

        assertThat(resultado).isNotNull().hasStackTraceContaining("SINIESTROS_CLAVE_CIFRADO");
    }
}
