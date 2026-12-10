package co.andina.siniestros.domain.exception;

public class SiniestroNoEncontradoException extends RecursoNoEncontradoException {

    public SiniestroNoEncontradoException(String id) {
        super("No existe el siniestro " + id);
    }
}
