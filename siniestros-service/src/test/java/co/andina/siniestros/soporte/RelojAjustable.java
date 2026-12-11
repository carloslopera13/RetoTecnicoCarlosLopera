package co.andina.siniestros.soporte;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.util.concurrent.atomic.AtomicReference;

public class RelojAjustable extends Clock {

    private final AtomicReference<Instant> actual;
    private final ZoneId zona;

    public RelojAjustable(Instant inicial, ZoneId zona) {
        this.actual = new AtomicReference<>(inicial);
        this.zona = zona;
    }

    public void avanzar(Duration duracion) {
        actual.updateAndGet(instante -> instante.plus(duracion));
    }

    @Override
    public ZoneId getZone() {
        return zona;
    }

    @Override
    public Clock withZone(ZoneId otraZona) {
        return new RelojAjustable(actual.get(), otraZona);
    }

    @Override
    public Instant instant() {
        return actual.get();
    }
}
