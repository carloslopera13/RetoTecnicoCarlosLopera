package co.andina.siniestros.application.port.out;

public record OrdenTesoreria(String ordenId, String referenciaExterna, long valor, String estado) {
}
