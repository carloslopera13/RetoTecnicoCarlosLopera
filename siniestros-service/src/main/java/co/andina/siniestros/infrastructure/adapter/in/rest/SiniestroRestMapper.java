package co.andina.siniestros.infrastructure.adapter.in.rest;

import co.andina.siniestros.application.port.in.SolicitudLiquidacion;
import co.andina.siniestros.domain.model.AvisoSiniestro;
import co.andina.siniestros.domain.model.Beneficiario;
import co.andina.siniestros.domain.model.Cobertura;
import co.andina.siniestros.domain.model.CuentaBancaria;
import co.andina.siniestros.domain.model.PaginaSiniestros;
import co.andina.siniestros.domain.model.ResultadoLiquidacion;
import co.andina.siniestros.domain.model.Siniestro;
import co.andina.siniestros.domain.model.SiniestroResumen;
import co.andina.siniestros.domain.service.Enmascarador;
import co.andina.siniestros.infrastructure.adapter.in.rest.dto.AvisoSiniestroRequest;
import co.andina.siniestros.infrastructure.adapter.in.rest.dto.BeneficiarioResponse;
import co.andina.siniestros.infrastructure.adapter.in.rest.dto.CuentaResponse;
import co.andina.siniestros.infrastructure.adapter.in.rest.dto.LiquidacionRequest;
import co.andina.siniestros.infrastructure.adapter.in.rest.dto.LiquidacionResponse;
import co.andina.siniestros.infrastructure.adapter.in.rest.dto.PaginaSiniestrosResponse;
import co.andina.siniestros.infrastructure.adapter.in.rest.dto.SiniestroRegistradoResponse;
import co.andina.siniestros.infrastructure.adapter.in.rest.dto.SiniestroResumenResponse;

public final class SiniestroRestMapper {

    private SiniestroRestMapper() {
    }

    public static AvisoSiniestro aAviso(AvisoSiniestroRequest request) {
        return new AvisoSiniestro(request.placa(), request.fechaOcurrencia(),
                Cobertura.valueOf(request.coberturaReportada()), request.valorEstimadoReparacion(), request.descripcion());
    }

    public static SiniestroRegistradoResponse aRegistrado(Siniestro siniestro) {
        return new SiniestroRegistradoResponse(siniestro.id(), siniestro.estado().name());
    }

    public static SolicitudLiquidacion aSolicitud(String requestId, String siniestroId, LiquidacionRequest request) {
        var beneficiario = request.beneficiario();
        var cuenta = request.cuenta();
        return new SolicitudLiquidacion(requestId, siniestroId,
                new Beneficiario(beneficiario.tipoDocumento(), beneficiario.numeroDocumento(), beneficiario.nombre()),
                new CuentaBancaria(cuenta.banco(), cuenta.tipo(), cuenta.numero()));
    }

    public static LiquidacionResponse aLiquidacion(ResultadoLiquidacion resultado) {
        var liquidacion = resultado.liquidacion();
        var beneficiario = resultado.beneficiario();
        var cuenta = resultado.cuenta();
        return new LiquidacionResponse(resultado.siniestroId(), liquidacion.coberturaAplicada().name(),
                liquidacion.deducible(), liquidacion.valorAPagar(), resultado.estadoPago().name(), resultado.ordenId(),
                new BeneficiarioResponse(beneficiario.tipoDocumento(),
                        Enmascarador.enmascarar(beneficiario.numeroDocumento()), beneficiario.nombre()),
                new CuentaResponse(cuenta.banco(), cuenta.tipo(), Enmascarador.enmascarar(cuenta.numero())));
    }

    public static PaginaSiniestrosResponse aPagina(PaginaSiniestros pagina) {
        return new PaginaSiniestrosResponse(pagina.polizaNumero(), pagina.desde(), pagina.hasta(), pagina.pagina(),
                pagina.tamano(), pagina.hayMas(),
                pagina.siniestros().stream().map(SiniestroRestMapper::aResumen).toList());
    }

    private static SiniestroResumenResponse aResumen(SiniestroResumen resumen) {
        return new SiniestroResumenResponse(resumen.id(), resumen.placa(), resumen.fechaOcurrencia(),
                resumen.cobertura().name(), resumen.valorAPagar(), resumen.estado().name());
    }
}
