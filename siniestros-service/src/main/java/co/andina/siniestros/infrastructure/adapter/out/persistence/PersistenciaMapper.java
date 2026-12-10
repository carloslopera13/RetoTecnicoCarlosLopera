package co.andina.siniestros.infrastructure.adapter.out.persistence;

import co.andina.siniestros.domain.model.Cobertura;
import co.andina.siniestros.domain.model.EstadoSiniestro;
import co.andina.siniestros.domain.model.Poliza;
import co.andina.siniestros.domain.model.Siniestro;
import co.andina.siniestros.domain.model.Vehiculo;

public final class PersistenciaMapper {

    private PersistenciaMapper() {
    }

    public static Poliza aDominio(PolizaEntity entidad) {
        return new Poliza(entidad.numero(), entidad.tomadorTipoDocumento(), entidad.tomadorNumeroDocumento(),
                entidad.vigenciaDesde(), entidad.vigenciaHasta());
    }

    public static Vehiculo aDominio(VehiculoEntity entidad) {
        return new Vehiculo(entidad.placa(), entidad.polizaNumero(), entidad.valorComercial());
    }

    public static Siniestro aDominio(SiniestroEntity entidad) {
        return new Siniestro(entidad.id(), entidad.placa(), entidad.polizaNumero(), entidad.fechaOcurrencia(),
                entidad.fechaAviso(), Cobertura.valueOf(entidad.coberturaReportada()),
                entidad.valorEstimadoReparacion(), entidad.descripcion(), EstadoSiniestro.valueOf(entidad.estado()),
                coberturaOpcional(entidad.coberturaAplicada()), entidad.deducible(), entidad.valorAPagar());
    }

    public static SiniestroEntity aEntidad(Siniestro siniestro) {
        return new SiniestroEntity(siniestro.id(), siniestro.placa(), siniestro.polizaNumero(),
                siniestro.fechaOcurrencia(), siniestro.fechaAviso(), siniestro.coberturaReportada().name(),
                siniestro.valorEstimadoReparacion(), siniestro.descripcion(), siniestro.estado().name(),
                nombreOpcional(siniestro.coberturaAplicada()), siniestro.deducible(), siniestro.valorAPagar());
    }

    public static Cobertura coberturaOpcional(String valor) {
        return valor == null ? null : Cobertura.valueOf(valor);
    }

    private static String nombreOpcional(Cobertura cobertura) {
        return cobertura == null ? null : cobertura.name();
    }
}
