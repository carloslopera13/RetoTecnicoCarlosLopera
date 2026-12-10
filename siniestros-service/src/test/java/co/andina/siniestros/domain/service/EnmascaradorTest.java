package co.andina.siniestros.domain.service;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static org.assertj.core.api.Assertions.assertThat;

class EnmascaradorTest {

    @ParameterizedTest
    @CsvSource({
            "900123456, *****3456",
            "05504821773019, **********3019",
            "1234, ****",
            "12345, *2345",
            "12, **"})
    void debeDejarVisiblesSoloLosUltimosCuatro_cuandoSeEnmascara(String valor, String esperado) {
        var resultado = Enmascarador.enmascarar(valor);

        assertThat(resultado).isEqualTo(esperado);
    }
}
