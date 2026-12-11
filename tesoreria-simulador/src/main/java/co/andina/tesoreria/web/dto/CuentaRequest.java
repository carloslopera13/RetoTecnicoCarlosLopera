package co.andina.tesoreria.web.dto;

public record CuentaRequest(String banco, String tipo, String numero) {

    public boolean esValida() {
        return SolicitudOrdenPagoRequest.conTexto(banco) && SolicitudOrdenPagoRequest.conTexto(tipo)
                && SolicitudOrdenPagoRequest.conTexto(numero);
    }

    @Override
    public String toString() {
        return "CuentaRequest[banco=" + banco + ", tipo=" + tipo + "]";
    }
}
