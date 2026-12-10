package co.andina.siniestros.domain.model;

import co.andina.siniestros.domain.exception.BeneficiarioNoCorrespondeException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.catchThrowable;

class PolizaTest {

    private static final Poliza POLIZA = new Poliza("FL-200455", "NIT", "900481226",
            LocalDate.of(2026, 1, 1), LocalDate.of(2026, 12, 31));

    @ParameterizedTest
    @CsvSource({"2026-01-01, true", "2026-12-31, true", "2025-12-31, false", "2027-01-01, false"})
    void debeCubrirLosExtremosDeLaVigencia_cuandoLaFechaEstaEnElLimite(LocalDate fecha, boolean esperado) {
        var cubre = POLIZA.cubre(fecha);

        assertThat(cubre).isEqualTo(esperado);
    }

    @Test
    void debeAceptarAlTomador_cuandoEsPerdidaTotal() {
        var tomador = new Beneficiario("NIT", "900481226", "Transportes Andinos de Carga S.A.S.");

        assertThatCode(() -> POLIZA.verificarBeneficiario(Cobertura.PTD, tomador)).doesNotThrowAnyException();
    }

    @ParameterizedTest
    @CsvSource({"NIT, 900123456", "CC, 900481226"})
    void debeRechazarBeneficiario_cuandoEsPerdidaTotalYNoEsElTomador(String tipo, String numero) {
        var otro = new Beneficiario(tipo, numero, "Taller");

        var resultado = catchThrowable(() -> POLIZA.verificarBeneficiario(Cobertura.PTD, otro));

        assertThat(resultado).isInstanceOf(BeneficiarioNoCorrespondeException.class);
    }

    @Test
    void debeAceptarCualquierBeneficiario_cuandoEsPerdidaParcial() {
        var taller = new Beneficiario("NIT", "900123456", "Taller");

        assertThatCode(() -> POLIZA.verificarBeneficiario(Cobertura.PPD, taller)).doesNotThrowAnyException();
    }

    @Test
    void debeOmitirElDocumentoDelTomador_cuandoSeConvierteATexto() {
        var texto = POLIZA.toString();

        assertThat(texto).contains("FL-200455").doesNotContain("900481226");
    }
}
