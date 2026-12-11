package vn.glucocare;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.HashMap;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

/** Per-process login limit. Each expired window starts at the next failure. */
final class LoginAttempts {
    private record Attempt(int count, Instant since) {}
    private final Map<String,Attempt> attempts = new HashMap<>();
    private final Clock clock;
    private final Duration window = Duration.ofMinutes(15);
    LoginAttempts(Clock clock) { this.clock = clock; }
    private boolean expired(Attempt attempt) { return !attempt.since().plus(window).isAfter(clock.instant()); }
    synchronized void check(String email) {
        var attempt = attempts.get(email);
        if (attempt != null && expired(attempt)) { attempts.remove(email); return; }
        if (attempt != null && attempt.count() >= 10) throw new ResponseStatusException(HttpStatus.TOO_MANY_REQUESTS,"Thử lại sau 15 phút");
    }
    synchronized void failure(String email) {
        var previous = attempts.get(email);
        if (attempts.size() >= 10000) attempts.entrySet().removeIf(entry -> expired(entry.getValue()));
        if (previous == null && attempts.size() >= 10000) throw new ResponseStatusException(HttpStatus.TOO_MANY_REQUESTS,"Quá nhiều yêu cầu đăng nhập. Vui lòng thử lại sau.");
        attempts.put(email, previous == null || expired(previous) ? new Attempt(1, clock.instant()) : new Attempt(previous.count()+1,previous.since()));
    }
    synchronized void success(String email) { attempts.remove(email); }
}
