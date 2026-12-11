package co.andina.siniestros.domain.model;

public record OrdenPago(
        String siniestroId,
        String referenciaExterna,
        long valor,
        Beneficiario beneficiario,
        CuentaBancaria cuenta,
        EstadoPago estado,
        String ordenIdTesoreria) {

    public static OrdenPago pendiente(String siniestroId, long valor, Beneficiario beneficiario, CuentaBancaria cuenta) {
        return new OrdenPago(siniestroId, siniestroId, valor, beneficiario, cuenta, EstadoPago.PENDIENTE, null);
    }
}
