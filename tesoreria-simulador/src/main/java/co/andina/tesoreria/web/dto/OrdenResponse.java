package co.andina.tesoreria.web.dto;

import co.andina.tesoreria.dominio.OrdenRegistrada;

public record OrdenResponse(String ordenId, String referenciaExterna, long valor, String estado) {

    public static OrdenResponse de(OrdenRegistrada orden) {
        return new OrdenResponse(orden.ordenId(), orden.referenciaExterna(), orden.valor(), orden.estado());
    }
}
