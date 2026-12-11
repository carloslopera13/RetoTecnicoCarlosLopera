package co.andina.siniestros.application.port.in;

import co.andina.siniestros.domain.model.Beneficiario;
import co.andina.siniestros.domain.model.CuentaBancaria;

public record SolicitudLiquidacion(String requestId, String siniestroId, Beneficiario beneficiario, CuentaBancaria cuenta) {
}
