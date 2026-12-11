package co.andina.siniestros.infrastructure.adapter.out.tesoreria.dto;

import co.andina.siniestros.application.port.out.SolicitudOrdenPago;
import com.fasterxml.jackson.annotation.JsonProperty;

public record OrdenPagoTesoreriaRequest(
        @JsonProperty("referencia_externa") String referenciaExterna,
        @JsonProperty("beneficiario") BeneficiarioTesoreria beneficiario,
        @JsonProperty("cuenta") CuentaTesoreria cuenta,
        @JsonProperty("valor") long valor,
        @JsonProperty("concepto") String concepto) {

    public static OrdenPagoTesoreriaRequest de(SolicitudOrdenPago solicitud, String concepto) {
        var beneficiario = solicitud.beneficiario();
        var cuenta = solicitud.cuenta();
        return new OrdenPagoTesoreriaRequest(solicitud.referenciaExterna(),
                new BeneficiarioTesoreria(beneficiario.tipoDocumento(), beneficiario.numeroDocumento(), beneficiario.nombre()),
                new CuentaTesoreria(cuenta.banco(), cuenta.tipo(), cuenta.numero()),
                solicitud.valor(), concepto);
    }
}
