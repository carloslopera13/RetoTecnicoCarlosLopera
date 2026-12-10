package co.andina.siniestros.domain.model;

public record ResultadoLiquidacion(
        String siniestroId,
        Liquidacion liquidacion,
        EstadoPago estadoPago,
        String ordenId,
        Beneficiario beneficiario,
        CuentaBancaria cuenta) {
}
