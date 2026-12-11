package co.andina.tesoreria.dominio;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.Instant;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;

@Component
public class RepositorioOrdenes {

    private static final Logger LOG = LoggerFactory.getLogger(RepositorioOrdenes.class);
    private static final String FORMATO_ID = "OP-%07d";
    private static final String ESTADO_REGISTRADA = "REGISTRADA";

    private final Map<String, OrdenRegistrada> ordenes = new ConcurrentHashMap<>();
    private final AtomicLong consecutivo = new AtomicLong();
    private final Clock clock;

    public RepositorioOrdenes(Clock clock) {
        this.clock = clock;
    }

    public OrdenRegistrada registrar(String referenciaExterna, long valor, Instant visibleDesde) {
        String ordenId = FORMATO_ID.formatted(consecutivo.incrementAndGet());
        OrdenRegistrada orden = new OrdenRegistrada(ordenId, referenciaExterna, valor, ESTADO_REGISTRADA, visibleDesde);
        ordenes.put(ordenId, orden);
        LOG.info("Orden {} registrada para la referencia {}", ordenId, referenciaExterna);
        return orden;
    }

    public List<OrdenRegistrada> buscarPorReferencia(String referenciaExterna) {
        Instant ahora = clock.instant();
        return ordenes.values().stream()
                .filter(orden -> orden.referenciaExterna().equals(referenciaExterna) && orden.visibleEn(ahora))
                .sorted(Comparator.comparing(OrdenRegistrada::ordenId))
                .toList();
    }
}
