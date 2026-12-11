package co.andina.tesoreria.dominio;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

public record VentanaSolicitudes(List<Instant> instantes, boolean ultimaPermitida) {

    private static final Duration VENTANA = Duration.ofSeconds(1);

    public static VentanaSolicitudes vacia() {
        return new VentanaSolicitudes(List.of(), true);
    }

    public VentanaSolicitudes registrar(Instant ahora, int limite) {
        Instant inicio = ahora.minus(VENTANA);
        List<Instant> recientes = instantes.stream().filter(instante -> instante.isAfter(inicio)).toList();
        if (recientes.size() >= limite) {
            return new VentanaSolicitudes(recientes, false);
        }
        List<Instant> actualizadas = new ArrayList<>(recientes);
        actualizadas.add(ahora);
        return new VentanaSolicitudes(List.copyOf(actualizadas), true);
    }
}
