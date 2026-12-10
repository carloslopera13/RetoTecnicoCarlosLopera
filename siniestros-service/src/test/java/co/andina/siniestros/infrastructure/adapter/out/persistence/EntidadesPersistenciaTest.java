package co.andina.siniestros.infrastructure.adapter.out.persistence;

import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.time.LocalDateTime;

import static org.assertj.core.api.Assertions.assertThat;

class EntidadesPersistenciaTest {

    @Test
    void debeOmitirElDocumentoDelTomador_cuandoLaEntidadDePolizaSeConvierteATexto() {
        var entidad = new PolizaEntity("FL-200455", "flota", "Transportes Andinos de Carga S.A.S.", "NIT", "900481226",
                LocalDate.of(2026, 1, 1), LocalDate.of(2026, 12, 31));

        var texto = entidad.toString();

        assertThat(texto).contains("FL-200455").doesNotContain("900481226");
    }

    @Test
    void debeOmitirLosDatosCifrados_cuandoLaEntidadDeOrdenSeConvierteATexto() {
        var ahora = LocalDateTime.of(2026, 11, 20, 12, 0);
        var entidad = new OrdenPagoEntity(1L, "S-26-0004", "S-26-0004", 54_900_000L, "NIT", "documentoCifrado", "Taller",
                "Bancolombia", "AHORROS", "cuentaCifrada", "PENDIENTE", null, 0, ahora, null, 0L, ahora, ahora);

        var texto = entidad.toString();

        assertThat(texto).contains("S-26-0004", "PENDIENTE").doesNotContain("documentoCifrado", "cuentaCifrada");
    }
}
