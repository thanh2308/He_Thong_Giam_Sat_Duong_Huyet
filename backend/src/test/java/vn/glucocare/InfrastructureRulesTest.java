package vn.glucocare;

import java.sql.Timestamp;
import java.time.*;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class InfrastructureRulesTest {
    @Test void jdbcTimeNormalizationPreservesInstantAndNulls() {
        Instant at=Instant.parse("2026-10-31T06:30:00.123Z");
        assertEquals(at.atOffset(ZoneOffset.UTC),DatabaseConfig.normalize(Timestamp.from(at)));
        assertEquals(at.atOffset(ZoneOffset.UTC),DatabaseConfig.normalize(at.atOffset(ZoneOffset.ofHours(7))));
        assertNull(DatabaseConfig.normalize(null));assertEquals("untouched",DatabaseConfig.normalize("untouched"));
    }
    @Test void mealWindowUsesExactBoundariesRatherThanRoundedMinutes() {
        for(long seconds:new long[]{-1800,0,3600,7200}) assertTrue(CareService.mealWindow(Duration.ofSeconds(seconds)));
        for(long seconds:new long[]{-1801,1,30,3599,7201}) assertFalse(CareService.mealWindow(Duration.ofSeconds(seconds)));
    }
    @Test void expiredLoginWindowStartsAgainAndSuccessClearsFailures() {
        var at=new AtomicReference<>(Instant.parse("2026-10-31T06:00:00Z"));
        Clock clock=new Clock() {
            public ZoneId getZone(){return ZoneOffset.UTC;}
            public Clock withZone(ZoneId zone){return this;}
            public Instant instant(){return at.get();}
        };
        var limit=new LoginAttempts(clock);
        for(int i=0;i<10;i++){limit.check("a");limit.failure("a");}
        assertThrows(org.springframework.web.server.ResponseStatusException.class,()->limit.check("a"));
        at.set(at.get().plusSeconds(900));limit.check("a");
        for(int i=0;i<10;i++){limit.check("a");limit.failure("a");}
        assertThrows(org.springframework.web.server.ResponseStatusException.class,()->limit.check("a"));
        limit.success("a");assertDoesNotThrow(()->limit.check("a"));
    }
}
