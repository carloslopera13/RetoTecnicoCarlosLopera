package co.andina.siniestros.domain.exception;

public abstract class RecursoNoEncontradoException extends DomainException {

    protected RecursoNoEncontradoException(String mensaje) {
        super(mensaje);
    }
}
