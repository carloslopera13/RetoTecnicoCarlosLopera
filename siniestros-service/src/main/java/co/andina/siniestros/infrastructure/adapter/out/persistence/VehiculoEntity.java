package co.andina.siniestros.infrastructure.adapter.out.persistence;

import org.springframework.data.annotation.Id;
import org.springframework.data.relational.core.mapping.Table;

@Table("VEHICULO")
public record VehiculoEntity(
        @Id String placa,
        String polizaNumero,
        String marcaLinea,
        int modelo,
        long valorComercial) {
}
