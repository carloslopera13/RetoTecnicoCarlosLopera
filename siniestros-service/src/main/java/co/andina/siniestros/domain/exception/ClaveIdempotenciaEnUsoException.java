package co.andina.siniestros.domain.exception;

public class ClaveIdempotenciaEnUsoException extends ConflictoException {

    public ClaveIdempotenciaEnUsoException() {
        super("La X-Request-Id ya se usó en otra operación");
    }
}
