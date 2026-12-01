package com.pos;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.ZoneOffset;

/**
 * Reloj de pruebas que solo avanza cuando la prueba lo pide. Usa UTC para que la hora local
 * que ven los servicios sea exactamente la que la prueba fija.
 */
public final class RelojManual extends Clock {

    private Instant ahora;

    public RelojManual(LocalDateTime inicio) {
        poner(inicio);
    }

    public void poner(LocalDateTime momento) {
        ahora = momento.toInstant(ZoneOffset.UTC);
    }

    public void avanzar(Duration d) {
        ahora = ahora.plus(d);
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
        return ahora;
    }
}
