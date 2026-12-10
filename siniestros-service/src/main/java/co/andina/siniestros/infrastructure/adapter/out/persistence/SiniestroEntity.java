package co.andina.siniestros.infrastructure.adapter.out.persistence;

import org.springframework.data.annotation.Id;
import org.springframework.data.relational.core.mapping.Column;
import org.springframework.data.relational.core.mapping.Table;

import java.time.LocalDate;

@Table("SINIESTRO")
public record SiniestroEntity(
        @Id String id,
        String placa,
        String polizaNumero,
        LocalDate fechaOcurrencia,
        LocalDate fechaAviso,
        String coberturaReportada,
        long valorEstimadoReparacion,
        String descripcion,
        String estado,
        String coberturaAplicada,
        Long deducible,
        @Column("VALOR_A_PAGAR") Long valorAPagar) {
}
