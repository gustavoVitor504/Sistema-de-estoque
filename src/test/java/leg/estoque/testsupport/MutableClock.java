package leg.estoque.testsupport;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;

/** Relógio controlável para testar janelas de tempo sem esperar de verdade. */
public class MutableClock extends Clock {

    private Instant instante;
    private final ZoneId zona;

    public MutableClock(Instant inicio) {
        this(inicio, ZoneOffset.UTC);
    }

    private MutableClock(Instant inicio, ZoneId zona) {
        this.instante = inicio;
        this.zona = zona;
    }

    public void avancar(Duration duracao) {
        this.instante = this.instante.plus(duracao);
    }

    @Override
    public ZoneId getZone() {
        return zona;
    }

    @Override
    public Clock withZone(ZoneId zone) {
        return new MutableClock(instante, zone);
    }

    @Override
    public Instant instant() {
        return instante;
    }
}