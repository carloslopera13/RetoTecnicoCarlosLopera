package co.andina.siniestros.domain.exception;

public class PolizaNoEncontradaException extends RecursoNoEncontradoException {

    public PolizaNoEncontradaException(String numero) {
        super("No existe la póliza " + numero);
    }
}
