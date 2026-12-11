package co.andina.siniestros.domain.exception;

public class SolicitudDuplicadaException extends ConflictoException {

    public SolicitudDuplicadaException() {
        super("Otra solicitud con la misma X-Request-Id ya está en curso");
    }
}
