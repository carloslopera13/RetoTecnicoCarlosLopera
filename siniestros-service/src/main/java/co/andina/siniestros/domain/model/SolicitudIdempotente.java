package co.andina.siniestros.domain.model;

public record SolicitudIdempotente(String requestId, OperacionIdempotente operacion, String siniestroId) {

    public boolean esDe(OperacionIdempotente otraOperacion) {
        return operacion == otraOperacion;
    }

    public boolean correspondeA(OperacionIdempotente otraOperacion, String otroSiniestroId) {
        return esDe(otraOperacion) && siniestroId.equals(otroSiniestroId);
    }
}
