package co.andina.siniestros.domain.exception;

public class FechaOcurrenciaFuturaException extends SolicitudInvalidaException {

    public FechaOcurrenciaFuturaException() {
        super("La fecha de ocurrencia no puede ser posterior a hoy");
    }
}
