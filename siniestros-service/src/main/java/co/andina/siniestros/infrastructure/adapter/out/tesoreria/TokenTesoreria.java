package co.andina.siniestros.infrastructure.adapter.out.tesoreria;

import java.time.Instant;

public record TokenTesoreria(String valor, Instant renovarEn) {

    public boolean vigenteEn(Instant instante) {
        return instante.isBefore(renovarEn);
    }

    @Override
    public String toString() {
        return "TokenTesoreria[renovarEn=" + renovarEn + "]";
    }
}
