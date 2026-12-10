package co.andina.siniestros.domain.exception;

public class SiniestroYaLiquidadoException extends ConflictoException {

    public SiniestroYaLiquidadoException(String id) {
        super("El siniestro " + id + " ya fue liquidado");
    }
}
