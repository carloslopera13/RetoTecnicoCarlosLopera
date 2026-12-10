package co.andina.siniestros.domain.exception;

public class BeneficiarioNoCorrespondeException extends ReglaNegocioException {

    public BeneficiarioNoCorrespondeException() {
        super("En pérdida total el beneficiario debe ser el tomador de la póliza");
    }
}
