package co.andina.tesoreria;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.concurrent.atomic.AtomicReference;

public class RelojAjustable extends Clock {

    private final AtomicReference<Instant> actual;

    public RelojAjustable(Instant inicial) {
        this.actual = new AtomicReference<>(inicial);
    }

    public void avanzar(Duration duracion) {
        actual.updateAndGet(instante -> instante.plus(duracion));
    }

    @Override
    public ZoneId getZone() {
        return ZoneOffset.UTC;
    }

    @Override
    public Clock withZone(ZoneId zona) {
        return this;
    }

    @Override
    public Instant instant() {
        return actual.get();
    }
}
