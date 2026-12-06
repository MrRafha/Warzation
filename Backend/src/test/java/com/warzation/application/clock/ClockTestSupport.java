package com.warzation.application.clock;

import com.warzation.domain.world.World;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;

/** Relógio controlado e etapa que registra as viradas, para testar o relógio do mundo. */
@TestConfiguration(proxyBeanMethods = false)
public class ClockTestSupport {

    /** Abertura fixa dos mundos nos testes. */
    public static final Instant T0 = Instant.parse("2026-11-16T12:00:00Z");

    @Bean
    @Primary
    public MutableClock mutableClock() {
        return new MutableClock(T0);
    }

    @Bean
    public RecordingStep recordingStep() {
        return new RecordingStep();
    }

    /** Relógio que só anda quando o teste manda. */
    public static class MutableClock extends Clock {

        private volatile Instant now;

        public MutableClock(Instant now) {
            this.now = now;
        }

        public void set(Instant instant) {
            this.now = instant;
        }

        public void advance(Duration duration) {
            this.now = now.plus(duration);
        }

        public OffsetDateTime offsetNow() {
            return OffsetDateTime.ofInstant(now, ZoneOffset.UTC);
        }

        @Override
        public ZoneId getZone() {
            return ZoneOffset.UTC;
        }

        @Override
        public Clock withZone(ZoneId zone) {
            return this;
        }

        @Override
        public Instant instant() {
            return now;
        }
    }

    public record AppliedDay(String worldId, long day, Instant at) {
    }

    /** Registra cada virada aplicada, para conferir número e momento. */
    public static class RecordingStep implements DayStep {

        private final List<AppliedDay> applied = new CopyOnWriteArrayList<>();

        @Override
        public void apply(World world, long day, OffsetDateTime at) {
            applied.add(new AppliedDay(world.getId(), day, at.toInstant()));
        }

        public List<AppliedDay> appliedTo(String worldId) {
            return applied.stream().filter(a -> a.worldId().equals(worldId)).toList();
        }
    }
}
