package co.andina.siniestros.domain.exception;

import java.time.LocalDate;

public class SiniestroSinCoberturaException extends ReglaNegocioException {

    public SiniestroSinCoberturaException(LocalDate fechaOcurrencia) {
        super("El vehículo no tiene cobertura para la fecha de ocurrencia " + fechaOcurrencia);
    }
}
