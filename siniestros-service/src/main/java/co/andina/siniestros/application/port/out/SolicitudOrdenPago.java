package co.andina.siniestros.application.port.out;

import co.andina.siniestros.domain.model.Beneficiario;
import co.andina.siniestros.domain.model.CuentaBancaria;
import co.andina.siniestros.domain.model.OrdenPago;

public record SolicitudOrdenPago(String referenciaExterna, long valor, Beneficiario beneficiario, CuentaBancaria cuenta) {

    public static SolicitudOrdenPago de(OrdenPago orden) {
        return new SolicitudOrdenPago(orden.referenciaExterna(), orden.valor(), orden.beneficiario(), orden.cuenta());
    }
}
