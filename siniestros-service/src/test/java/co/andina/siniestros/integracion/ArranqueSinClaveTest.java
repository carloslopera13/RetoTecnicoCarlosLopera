package co.andina.siniestros.integracion;

import co.andina.siniestros.SiniestrosApplication;
import org.junit.jupiter.api.Test;
import org.springframework.boot.WebApplicationType;
import org.springframework.boot.builder.SpringApplicationBuilder;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

class ArranqueSinClaveTest {

    private static final String CLAVE_DE_PRUEBA = "--siniestros.cifrado.clave=Ki6VwwRC62eJ0e0CiuKh3dLvTct0wcUqOX5Fuy7Gpj0=";

    @Test
    void debeImpedirElArranque_cuandoNoHayPerfilNiClaveDeCifrado() {
        assumeTrue(System.getenv("SINIESTROS_CLAVE_CIFRADO") == null);
        var aplicacion = new SpringApplicationBuilder(SiniestrosApplication.class)
                .web(WebApplicationType.NONE)
                .properties("spring.r2dbc.url=r2dbc:h2:mem:///arranque-sin-clave", "spring.sql.init.mode=never",
                        "tesoreria.client-secret=solo-prueba");

        var resultado = catchThrowable(() -> aplicacion.run());

        assertThat(resultado).isNotNull().hasStackTraceContaining("SINIESTROS_CLAVE_CIFRADO");
    }

    @Test
    void debeImpedirElArranque_cuandoNoHaySecretoDeLaTesoreria() {
        assumeTrue(System.getenv("TESORERIA_CLIENT_SECRET") == null);
        var aplicacion = new SpringApplicationBuilder(SiniestrosApplication.class)
                .web(WebApplicationType.NONE)
                .properties("spring.r2dbc.url=r2dbc:h2:mem:///arranque-sin-secreto", "spring.sql.init.mode=never");

        var resultado = catchThrowable(() -> aplicacion.run(CLAVE_DE_PRUEBA, "--tesoreria.despachador.habilitado=false"));

        assertThat(resultado).isNotNull().hasStackTraceContaining("clientSecret");
    }

    @Test
    void debeImpedirElArranque_cuandoElPlazoDeReclamoNoCubreUnIntentoCompleto() {
        var aplicacion = new SpringApplicationBuilder(SiniestrosApplication.class)
                .web(WebApplicationType.NONE)
                .properties("spring.r2dbc.url=r2dbc:h2:mem:///arranque-plazo-corto", "spring.sql.init.mode=never");

        var resultado = catchThrowable(() -> aplicacion.run(CLAVE_DE_PRUEBA, "--tesoreria.client-secret=solo-prueba",
                "--tesoreria.despachador.habilitado=false", "--tesoreria.despachador.plazo-reclamo=45s"));

        assertThat(resultado).isNotNull().hasStackTraceContaining("plazo-reclamo");
    }
}
