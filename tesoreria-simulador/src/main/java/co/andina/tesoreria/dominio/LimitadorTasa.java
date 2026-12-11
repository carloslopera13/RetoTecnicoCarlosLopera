package co.andina.tesoreria.dominio;

import co.andina.tesoreria.config.SimuladorProperties;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

@Component
public class LimitadorTasa {

    private final Map<String, VentanaSolicitudes> ventanas = new ConcurrentHashMap<>();
    private final SimuladorProperties propiedades;
    private final Clock clock;

    public LimitadorTasa(SimuladorProperties propiedades, Clock clock) {
        this.propiedades = propiedades;
        this.clock = clock;
    }

    public boolean permitir(String clienteId) {
        return ventanas.compute(clienteId, (cliente, ventana) -> (ventana == null ? VentanaSolicitudes.vacia() : ventana)
                .registrar(clock.instant(), propiedades.limitePorSegundo())).ultimaPermitida();
    }
}
