package co.andina.siniestros.domain.exception;

public abstract class SolicitudInvalidaException extends DomainException {

    protected SolicitudInvalidaException(String mensaje) {
        super(mensaje);
    }
}
