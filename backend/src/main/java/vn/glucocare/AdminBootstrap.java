package vn.glucocare;

import java.util.Objects;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.core.annotation.Order;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/** Optional first administrator; never resets an existing administrator's password. */
@Component
@Order(100)
class AdminBootstrap implements CommandLineRunner {
    private final JdbcTemplate db;
    private final BCryptPasswordEncoder encoder;
    private final String email,password;
    AdminBootstrap(JdbcTemplate db,BCryptPasswordEncoder encoder,
        @Value("${app.demo-enabled}") boolean demo,@Value("${app.demo-password}") String demoPassword,
        @Value("${ADMIN_BOOTSTRAP_EMAIL:}") String email,@Value("${ADMIN_BOOTSTRAP_PASSWORD:}") String password) {
        this.db=db;this.encoder=encoder;
        this.email=demo?"admin@glucocare.vn":email.trim().toLowerCase(java.util.Locale.ROOT);
        this.password=demo?demoPassword:password;
    }
    @Override @Transactional public void run(String... args) {
        if(email.isBlank() || Objects.requireNonNull(db.queryForObject("SELECT COUNT(*) FROM users WHERE role='ADMIN'",Integer.class))>0)return;
        if(!email.matches("^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$"))throw new IllegalStateException("Invalid ADMIN_BOOTSTRAP_EMAIL");
        PatientController.validatePassword(password);
        if(password.length()<10)throw new IllegalStateException("ADMIN_BOOTSTRAP_PASSWORD must contain at least 10 characters");
        db.update("INSERT INTO users (id,email,password_hash,name,role) VALUES (?,?,?,?,?)",CareService.id(),email,encoder.encode(password),"Quản trị GlucoCare","ADMIN");
    }
}
