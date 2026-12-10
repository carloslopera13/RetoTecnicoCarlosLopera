package co.andina.siniestros.infrastructure.adapter.out.persistence;

import co.andina.siniestros.application.port.out.SiniestroRepositoryPort;
import co.andina.siniestros.domain.model.Cobertura;
import co.andina.siniestros.domain.model.ConsultaSiniestros;
import co.andina.siniestros.domain.model.EstadoSiniestro;
import co.andina.siniestros.domain.model.Liquidacion;
import co.andina.siniestros.domain.model.Siniestro;
import co.andina.siniestros.domain.model.SiniestroResumen;
import io.r2dbc.spi.Readable;
import org.springframework.data.r2dbc.core.R2dbcEntityTemplate;
import org.springframework.r2dbc.core.DatabaseClient;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

import java.time.LocalDate;

@Component
public class SiniestroPersistenceAdapter implements SiniestroRepositoryPort {

    static final String SQL_SIGUIENTE_CONSECUTIVO = "SELECT NEXT VALUE FOR seq_siniestro";

    static final String SQL_MARCAR_LIQUIDADO = """
            UPDATE siniestro
               SET estado = 'liquidado', cobertura_aplicada = :cobertura, deducible = :deducible, valor_a_pagar = :valor
             WHERE id = :id AND estado = 'avisado'""";

    static final String SQL_PAGINA_POR_POLIZA = """
            SELECT id, placa, fecha_ocurrencia, cobertura_reportada, cobertura_aplicada, valor_a_pagar, estado
              FROM siniestro
             WHERE poliza_numero = :poliza AND fecha_ocurrencia BETWEEN :desde AND :hasta
             ORDER BY fecha_ocurrencia DESC, id DESC
             LIMIT :limite OFFSET :desplazamiento""";

    private final SiniestroR2dbcRepository repositorio;
    private final R2dbcEntityTemplate plantilla;
    private final DatabaseClient clienteBd;

    public SiniestroPersistenceAdapter(SiniestroR2dbcRepository repositorio, R2dbcEntityTemplate plantilla,
                                       DatabaseClient clienteBd) {
        this.repositorio = repositorio;
        this.plantilla = plantilla;
        this.clienteBd = clienteBd;
    }

    @Override
    public Mono<Long> siguienteConsecutivo() {
        return clienteBd.sql(SQL_SIGUIENTE_CONSECUTIVO)
                .map(fila -> fila.get(0, Long.class))
                .one();
    }

    @Override
    public Mono<Siniestro> registrar(Siniestro siniestro) {
        return plantilla.insert(PersistenciaMapper.aEntidad(siniestro)).map(PersistenciaMapper::aDominio);
    }

    @Override
    public Mono<Siniestro> buscarPorId(String id) {
        return repositorio.findById(id).map(PersistenciaMapper::aDominio);
    }

    @Override
    public Mono<Boolean> marcarLiquidado(String id, Liquidacion liquidacion) {
        return clienteBd.sql(SQL_MARCAR_LIQUIDADO)
                .bind("cobertura", liquidacion.coberturaAplicada().name())
                .bind("deducible", liquidacion.deducible())
                .bind("valor", liquidacion.valorAPagar())
                .bind("id", id)
                .fetch()
                .rowsUpdated()
                .map(filas -> filas > 0);
    }

    @Override
    public Flux<SiniestroResumen> buscarPorPoliza(ConsultaSiniestros consulta) {
        return clienteBd.sql(SQL_PAGINA_POR_POLIZA)
                .bind("poliza", consulta.polizaNumero())
                .bind("desde", consulta.desde())
                .bind("hasta", consulta.hasta())
                .bind("limite", consulta.limiteConExceso())
                .bind("desplazamiento", consulta.desplazamiento())
                .map(SiniestroPersistenceAdapter::aResumen)
                .all();
    }

    private static SiniestroResumen aResumen(Readable fila) {
        return new SiniestroResumen(
                fila.get("id", String.class),
                fila.get("placa", String.class),
                fila.get("fecha_ocurrencia", LocalDate.class),
                Cobertura.valueOf(fila.get("cobertura_reportada", String.class)),
                PersistenciaMapper.coberturaOpcional(fila.get("cobertura_aplicada", String.class)),
                fila.get("valor_a_pagar", Long.class),
                EstadoSiniestro.valueOf(fila.get("estado", String.class)));
    }
}
