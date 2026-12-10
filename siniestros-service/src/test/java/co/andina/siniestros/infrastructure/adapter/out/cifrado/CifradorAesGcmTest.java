package co.andina.siniestros.infrastructure.adapter.out.cifrado;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.Base64;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;

class CifradorAesGcmTest {

    private static final String CLAVE = Base64.getEncoder().encodeToString(new byte[32]);
    private final CifradorAesGcm cifrador = new CifradorAesGcm(CLAVE);

    @Test
    void debeRecuperarElTextoOriginal_cuandoSeCifraYDescifra() {
        var cifrado = cifrador.cifrar("05504821773019");

        var descifrado = cifrador.descifrar(cifrado);

        assertThat(descifrado).isEqualTo("05504821773019");
        assertThat(cifrado).doesNotContain("05504821773019");
    }

    @Test
    void debeProducirCifradosDistintos_cuandoSeCifraDosVecesElMismoTexto() {
        var primero = cifrador.cifrar("900123456");

        var segundo = cifrador.cifrar("900123456");

        assertThat(primero).isNotEqualTo(segundo);
    }

    @Test
    void debeFallar_cuandoElTextoCifradoFueAlterado() {
        var bytes = Base64.getDecoder().decode(cifrador.cifrar("900123456"));
        bytes[bytes.length - 1] ^= 1;
        var alterado = Base64.getEncoder().encodeToString(bytes);

        var resultado = catchThrowable(() -> cifrador.descifrar(alterado));

        assertThat(resultado).isInstanceOf(IllegalStateException.class).hasMessage("No fue posible descifrar el dato");
    }

    @Test
    void debeFallar_cuandoElTextoCifradoNoEsBase64() {
        var resultado = catchThrowable(() -> cifrador.descifrar("%%%"));

        assertThat(resultado).isInstanceOf(IllegalStateException.class);
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(strings = {"no-es-base64!", "AAAA"})
    void debeImpedirElArranque_cuandoLaClaveNoEsBase64DeTreintaYDosBytes(String clave) {
        var resultado = catchThrowable(() -> new CifradorAesGcm(clave));

        assertThat(resultado).isInstanceOf(IllegalStateException.class).hasMessageContaining("SINIESTROS_CLAVE_CIFRADO");
    }
}
