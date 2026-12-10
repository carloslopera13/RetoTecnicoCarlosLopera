package co.andina.siniestros.domain.model;

import co.andina.siniestros.domain.exception.BeneficiarioNoCorrespondeException;
import co.andina.siniestros.domain.exception.SiniestroSinCoberturaException;

import java.time.LocalDate;

public record Poliza(
        String numero,
        String tomadorTipoDocumento,
        String tomadorNumeroDocumento,
        LocalDate vigenciaDesde,
        LocalDate vigenciaHasta) {

    public boolean cubre(LocalDate fechaOcurrencia) {
        return !fechaOcurrencia.isBefore(vigenciaDesde) && !fechaOcurrencia.isAfter(vigenciaHasta);
    }

    public void verificarCobertura(LocalDate fechaOcurrencia) {
        if (!cubre(fechaOcurrencia)) {
            throw new SiniestroSinCoberturaException(fechaOcurrencia);
        }
    }

    public void verificarBeneficiario(Cobertura coberturaAplicada, Beneficiario beneficiario) {
        if (coberturaAplicada == Cobertura.PTD && !esTomador(beneficiario)) {
            throw new BeneficiarioNoCorrespondeException();
        }
    }

    private boolean esTomador(Beneficiario beneficiario) {
        return tomadorTipoDocumento.equals(beneficiario.tipoDocumento())
                && tomadorNumeroDocumento.equals(beneficiario.numeroDocumento());
    }

    @Override
    public String toString() {
        return "Poliza[numero=" + numero + ", vigenciaDesde=" + vigenciaDesde + ", vigenciaHasta=" + vigenciaHasta + "]";
    }
}
