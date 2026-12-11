package co.andina.tesoreria.dominio;

import java.time.Instant;

public record OrdenRegistrada(String ordenId, String referenciaExterna, long valor, String estado, Instant visibleDesde) {

    public boolean visibleEn(Instant instante) {
        return !visibleDesde.isAfter(instante);
    }
}
