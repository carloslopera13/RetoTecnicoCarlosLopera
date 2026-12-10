package co.andina.siniestros.domain.model;

import co.andina.siniestros.domain.exception.RangoConsultaInvalidoException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;

class ConsultaSiniestrosTest {

    private static final LocalDate HOY = LocalDate.of(2026, 11, 20);

    @Test
    void debeUsarNoventaDiasHastaHoyYPaginaPorDefecto_cuandoNoLlegaNingunFiltro() {
        var consulta = ConsultaSiniestros.resolver("FL-200455", null, null, null, null, HOY);

        assertThat(consulta).isEqualTo(new ConsultaSiniestros("FL-200455", LocalDate.of(2026, 8, 22), HOY, 0, 100));
    }

    @Test
    void debeCalcularDesdeNoventaDiasAntes_cuandoSoloLlegaHasta() {
        var consulta = ConsultaSiniestros.resolver("FL-200455", null, LocalDate.of(2026, 10, 31), 1, 50, HOY);

        assertThat(consulta.desde()).isEqualTo(LocalDate.of(2026, 8, 2));
        assertThat(consulta.pagina()).isEqualTo(1);
        assertThat(consulta.tamano()).isEqualTo(50);
    }

    @Test
    void debeUsarHoyComoHasta_cuandoSoloLlegaDesde() {
        var consulta = ConsultaSiniestros.resolver("FL-200455", LocalDate.of(2026, 1, 1), null, null, null, HOY);

        assertThat(consulta.desde()).isEqualTo(LocalDate.of(2026, 1, 1));
        assertThat(consulta.hasta()).isEqualTo(HOY);
    }

    @Test
    void debeCalcularLimiteYDesplazamiento_cuandoSePideUnaPagina() {
        var consulta = new ConsultaSiniestros("FL-200455", HOY, HOY, 3, 100);

        assertThat(consulta.limiteConExceso()).isEqualTo(101);
        assertThat(consulta.desplazamiento()).isEqualTo(300L);
    }

    @Test
    void debeAceptarElRangoMaximo_cuandoMideExactamente366Dias() {
        var consulta = new ConsultaSiniestros("FL-200455", HOY.minusDays(366), HOY, 0, 500);

        assertThat(consulta.tamano()).isEqualTo(500);
    }

    @ParameterizedTest
    @CsvSource({
            "2026-11-21, 2026-11-20, 0, 100",
            "2025-11-18, 2026-11-20, 0, 100",
            "2026-11-01, 2026-11-20, -1, 100",
            "2026-11-01, 2026-11-20, 0, 0",
            "2026-11-01, 2026-11-20, 0, 501"})
    void debeLanzarRangoInvalido_cuandoLosFiltrosNoSonValidos(LocalDate desde, LocalDate hasta, int pagina, int tamano) {
        var resultado = catchThrowable(() -> ConsultaSiniestros.resolver("FL-200455", desde, hasta, pagina, tamano, HOY));

        assertThat(resultado).isInstanceOf(RangoConsultaInvalidoException.class);
    }
}
