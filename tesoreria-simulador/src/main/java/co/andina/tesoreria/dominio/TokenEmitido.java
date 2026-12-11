package co.andina.tesoreria.dominio;

import java.time.Instant;

public record TokenEmitido(String valor, String clienteId, Instant expiraEn) {

    public boolean vigenteEn(Instant instante) {
        return instante.isBefore(expiraEn);
    }

    @Override
    public String toString() {
        return "TokenEmitido[clienteId=" + clienteId + ", expiraEn=" + expiraEn + "]";
    }
}
