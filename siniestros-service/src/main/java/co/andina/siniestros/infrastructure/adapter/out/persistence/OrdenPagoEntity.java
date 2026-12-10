package co.andina.siniestros.infrastructure.adapter.out.persistence;

import org.springframework.data.annotation.Id;
import org.springframework.data.relational.core.mapping.Table;

import java.time.LocalDateTime;

@Table("ORDEN_PAGO")
public record OrdenPagoEntity(
        @Id Long id,
        String siniestroId,
        String referenciaExterna,
        long valor,
        String beneficiarioTipoDocumento,
        String beneficiarioDocumentoCifrado,
        String beneficiarioNombre,
        String cuentaBanco,
        String cuentaTipo,
        String cuentaNumeroCifrado,
        String estado,
        String ordenIdTesoreria,
        int intentos,
        LocalDateTime proximoIntento,
        String ultimoError,
        long version,
        LocalDateTime creadoEn,
        LocalDateTime actualizadoEn) {

    @Override
    public String toString() {
        return "OrdenPagoEntity[id=" + id + ", siniestroId=" + siniestroId + ", estado=" + estado + "]";
    }
}
