package co.andina.tesoreria.web.dto;

public record SolicitudOrdenPagoRequest(String referenciaExterna, BeneficiarioRequest beneficiario, CuentaRequest cuenta,
                                        Long valor, String concepto) {

    public boolean esValida() {
        return conTexto(referenciaExterna) && conTexto(concepto) && valor != null && valor > 0
                && beneficiario != null && beneficiario.esValido()
                && cuenta != null && cuenta.esValida();
    }

    static boolean conTexto(String valor) {
        return valor != null && !valor.isBlank();
    }
}
