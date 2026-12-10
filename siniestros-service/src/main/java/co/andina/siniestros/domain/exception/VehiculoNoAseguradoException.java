package co.andina.siniestros.domain.exception;

public class VehiculoNoAseguradoException extends ReglaNegocioException {

    public VehiculoNoAseguradoException(String placa) {
        super("El vehículo " + placa + " no está asegurado");
    }
}
