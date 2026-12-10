package co.andina.siniestros.domain.exception;

public abstract class ReglaNegocioException extends DomainException {

    protected ReglaNegocioException(String mensaje) {
        super(mensaje);
    }
}
