package co.andina.tesoreria.web.dto;

public record BeneficiarioRequest(String tipoDocumento, String numeroDocumento, String nombre) {

    public boolean esValido() {
        return SolicitudOrdenPagoRequest.conTexto(tipoDocumento) && SolicitudOrdenPagoRequest.conTexto(numeroDocumento)
                && SolicitudOrdenPagoRequest.conTexto(nombre);
    }

    @Override
    public String toString() {
        return "BeneficiarioRequest[tipoDocumento=" + tipoDocumento + ", nombre=" + nombre + "]";
    }
}
