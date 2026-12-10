package co.andina.siniestros.domain.exception;

public abstract class ConflictoException extends DomainException {

    protected ConflictoException(String mensaje) {
        super(mensaje);
    }
}
