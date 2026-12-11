package vn.glucocare;

import java.time.*;
import org.springframework.boot.CommandLineRunner;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
@org.springframework.core.annotation.Order(0)
class DemoData implements CommandLineRunner {
    private final JdbcTemplate db;
    private final BCryptPasswordEncoder encoder;
    private final boolean enabled;
    private final String password;
    DemoData(JdbcTemplate db, BCryptPasswordEncoder encoder, @Value("${app.demo-enabled}") boolean enabled, @Value("${app.demo-password}") String password) {
        this.db=db; this.encoder=encoder; this.enabled=enabled; this.password=password;
    }
    @Override @Transactional public void run(String... args) {
        if (!enabled) return;
        if (password.length()<10) throw new IllegalStateException("DEMO_PASSWORD must contain at least 10 characters");
        if (java.util.Objects.requireNonNull(db.queryForObject("SELECT COUNT(*) FROM users", Integer.class))>0) return;
        String hash=encoder.encode(password);
        db.update("INSERT INTO users (id,email,password_hash,name,role) VALUES (?,?,?,?,?)", "doctor-demo","doctor@glucocare.vn",hash,"BS. Nguyễn Minh Anh","DOCTOR");
        db.update("INSERT INTO users (id,email,password_hash,name,role) VALUES (?,?,?,?,?)", "patient-a","patient.a@glucocare.vn",hash,"Nguyễn Văn An","PATIENT");
        db.update("INSERT INTO users (id,email,password_hash,name,role) VALUES (?,?,?,?,?)", "patient-b","patient.b@glucocare.vn",hash,"Trần Thị Bình","PATIENT");
        db.update("INSERT INTO patient_profiles VALUES (?,?,?,?,?,?,?,?)", "patient-a",52,168,68,"TYPE_2","Metformin theo đơn bác sĩ","","");
        db.update("INSERT INTO patient_profiles VALUES (?,?,?,?,?,?,?,?)", "patient-b",61,155,59,"TYPE_2","Theo đơn bác sĩ","","soy");
        for (String p : new String[]{"patient-a","patient-b"}) {
            db.update("INSERT INTO care_assignments VALUES (?,?)","doctor-demo",p);
            db.update("INSERT INTO glucose_targets VALUES (?,?,?,?,?,?,?,?,?,?,?,?)", "target-"+p,p,1,80,130,180,p.equals("patient-a")?40:30,p.equals("patient-a")?65:50,400,650,"doctor-demo",Instant.now().atOffset(ZoneOffset.UTC));
            double[] values={108,125,158,174,151,128,112};
            for (int i=0;i<values.length;i++) {
                var at=Instant.now().minus(Duration.ofHours(24-i*3)).atOffset(ZoneOffset.UTC);
                db.update("INSERT INTO glucose_readings VALUES (?,?,?,?,?,?,?,?,?,?,?,?,?)",p+"-seed-"+i,p,values[i],values[i],"mg/dL",at,i%2==0?"FASTING":"POST_MEAL","SIMULATOR","VALID","",false,"seed-"+i,at);
            }
        }
    }
}
