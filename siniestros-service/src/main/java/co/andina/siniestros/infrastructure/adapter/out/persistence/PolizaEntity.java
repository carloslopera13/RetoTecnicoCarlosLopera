package co.andina.siniestros.infrastructure.adapter.out.persistence;

import org.springframework.data.annotation.Id;
import org.springframework.data.relational.core.mapping.Table;

import java.time.LocalDate;

@Table("POLIZA")
public record PolizaEntity(
        @Id String numero,
        String tipo,
        String tomadorNombre,
        String tomadorTipoDocumento,
        String tomadorNumeroDocumento,
        LocalDate vigenciaDesde,
        LocalDate vigenciaHasta) {

    @Override
    public String toString() {
        return "PolizaEntity[numero=" + numero + ", tipo=" + tipo + ", vigenciaDesde=" + vigenciaDesde
                + ", vigenciaHasta=" + vigenciaHasta + "]";
    }
}
