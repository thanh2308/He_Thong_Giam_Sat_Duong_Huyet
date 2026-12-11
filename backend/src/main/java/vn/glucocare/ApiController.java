package vn.glucocare;

import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.security.SecureRandom;
import java.time.*;
import java.util.*;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/v1")
class ApiController {
    private final CareService care;
    private final BCryptPasswordEncoder encoder;
    private final boolean demo;
    private final LoginAttempts attempts=new LoginAttempts(Clock.systemUTC());
    ApiController(CareService care,BCryptPasswordEncoder encoder,@Value("${app.demo-enabled}") boolean demo) {this.care=care;this.encoder=encoder;this.demo=demo;}
    record Login(@NotBlank @Email String email,@NotBlank @Size(max=100) String password) {}
    record Reading(@Positive double value,@NotBlank String unit,@NotNull Instant measuredAt,@NotBlank String context,@NotBlank String source,@NotBlank String quality,@NotNull @Size(max=500) String symptoms,boolean needsAssistance,@NotBlank @Size(max=100) String idempotencyKey) {}
    record Item(@NotBlank String food_id,@Positive @Max(1000) double grams) {}
    record Meal(@NotBlank String planId,@NotNull Instant startedAt,@NotEmpty @Size(max=15) List<@Valid Item> items,@NotNull @Size(max=1000) String notes) {}
    record Transition(@NotBlank String status) {}
    record Target(@Min(70) @Max(150) double fastingLow,@Min(80) @Max(200) double fastingHigh,@Min(100) @Max(250) double postmealHigh,@Min(10) @Max(150) double mealCarbMin,@Min(10) @Max(150) double mealCarbMax,@Min(100) @Max(1500) double mealKcalMin,@Min(100) @Max(1500) double mealKcalMax) {}
    record Simulation(@Min(0) @Max(5) int step,@NotBlank @Size(max=50) @Pattern(regexp="[a-zA-Z0-9-]+") String runId,@NotNull Instant startedAt,@NotBlank String scenario) {}
    @PostMapping("/auth/login") synchronized Map<String,Object> login(@Valid @RequestBody Login r) {
        String email=r.email().trim().toLowerCase(Locale.ROOT);
        attempts.check(email);
        var users=care.db().queryForList("SELECT * FROM users WHERE email=?",email);
        String dummy="$2a$10$N9qo8uLOickgx2ZMRZoMyeIjZAgcfl7p92ldGxad68LJZdL17lhWy";
        boolean matches=encoder.matches(r.password(),users.isEmpty()?dummy:users.get(0).get("password_hash").toString());
        if(users.isEmpty() || !matches || !Boolean.TRUE.equals(users.get(0).get("enabled"))) {
            attempts.failure(email);
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED,"Email hoặc mật khẩu không đúng");
        }
        attempts.success(email); var u=users.get(0); byte[] bytes=new byte[32]; new SecureRandom().nextBytes(bytes); String token=Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
        care.db().update("DELETE FROM sessions WHERE expires_at<?",CareService.now());
        care.db().update("INSERT INTO sessions VALUES (?,?,?)",Security.hash(token),u.get("id"),CareService.now().plusHours(12));
        return Map.of("token",token,"user",Map.of("id",u.get("id"),"name",u.get("name"),"role",u.get("role")),"demo",demo);
    }
    @GetMapping("/auth/me") Map<String,Object> me(@AuthenticationPrincipal Security.Actor a) {return Map.of("user",a,"demo",demo);}
    @PostMapping("/auth/logout") @Transactional void logout(@RequestHeader("Authorization") String token) {
        String hash=Security.hash(token.substring(7));
        care.db().update("UPDATE notification_devices SET enabled=FALSE WHERE session_hash=?",hash);
        care.db().update("DELETE FROM sessions WHERE token_hash=?",hash);
    }
    @GetMapping("/patients") List<Map<String,Object>> patients(@AuthenticationPrincipal Security.Actor a) {
        String sql="SELECT u.id,u.name,p.age,p.diabetes_type FROM users u JOIN patient_profiles p ON p.id=u.id";
        if(a.role().equals("PATIENT")) return care.db().queryForList(sql+" WHERE u.id=?",a.id());
        if(a.role().equals("ADMIN")) return care.db().queryForList(sql+" ORDER BY u.name");
        return care.db().queryForList(sql+" JOIN care_assignments c ON c.patient_id=p.id WHERE c.clinician_id=? ORDER BY u.name",a.id());
    }
    @GetMapping("/patients/{p}") Map<String,Object> profile(@AuthenticationPrincipal Security.Actor a,@PathVariable String p) {return care.profile(a,p);}
    @GetMapping("/patients/{p}/readings") List<Map<String,Object>> readings(@AuthenticationPrincipal Security.Actor a,@PathVariable String p) {care.access(a,p);care.audit(a,p,"VIEW_READINGS");return care.db().queryForList("SELECT * FROM glucose_readings WHERE patient_id=? ORDER BY measured_at DESC LIMIT 1000",p);}
    @PostMapping("/patients/{p}/readings") Map<String,Object> reading(@AuthenticationPrincipal Security.Actor a,@PathVariable String p,@Valid @RequestBody Reading r) {return care.reading(a,p,r,false);}
    @GetMapping("/patients/{p}/alerts") List<Map<String,Object>> alerts(@AuthenticationPrincipal Security.Actor a,@PathVariable String p) {care.access(a,p);return care.db().queryForList("SELECT * FROM alerts WHERE patient_id=? ORDER BY created_at DESC LIMIT 200",p);}
    @PatchMapping("/patients/{p}/alerts/{id}") @Transactional Map<String,Object> transition(@AuthenticationPrincipal Security.Actor a,@PathVariable String p,@PathVariable String id,@Valid @RequestBody Transition r) {
        care.access(a,p); var rows=care.db().queryForList("SELECT * FROM alerts WHERE id=? AND patient_id=? FOR UPDATE",id,p);
        if(rows.isEmpty()) throw new ResponseStatusException(HttpStatus.NOT_FOUND,"Không tìm thấy cảnh báo");
        String old=rows.get(0).get("status").toString();
        boolean valid=switch(old) {case "PENDING" -> Set.of("DELIVERED","ACKNOWLEDGED").contains(r.status());case "DELIVERED" -> r.status().equals("ACKNOWLEDGED");case "ACKNOWLEDGED" -> r.status().equals("RESOLVED") && Set.of("DOCTOR","NUTRITIONIST").contains(a.role());default -> false;};
        if(!valid) throw new ResponseStatusException(HttpStatus.CONFLICT,"Trạng thái không hợp lệ. Chỉ chuyên viên được phân quyền mới có thể kết thúc cảnh báo đã xác nhận.");
        care.db().update("UPDATE alerts SET status=?,updated_at=?,resolved_by=? WHERE id=?",r.status(),CareService.now(),r.status().equals("RESOLVED")?a.id():null,id);care.audit(a,p,"ALERT_"+r.status());
        return care.db().queryForMap("SELECT * FROM alerts WHERE id=?",id);
    }
    @PostMapping("/patients/{p}/alerts/{id}/escalate") void escalate(@AuthenticationPrincipal Security.Actor a,@PathVariable String p,@PathVariable String id) {
        care.access(a,p);int count=care.db().update("UPDATE alerts SET escalated_at=?,updated_at=? WHERE id=? AND patient_id=? AND status<>'RESOLVED' AND escalated_at IS NULL",CareService.now(),CareService.now(),id,p);
        if(count==0){
            if(care.db().queryForObject("SELECT COUNT(*) FROM alerts WHERE id=? AND patient_id=? AND status<>'RESOLVED'",Integer.class,id,p)==0)throw new ResponseStatusException(HttpStatus.NOT_FOUND,"Không có cảnh báo đang mở");
            return;
        }
        care.audit(a,p,"ESCALATION_REQUEST_RECORDED",care.encode(Map.of("alert_id",id,"requested_by",a.id(),"state","RECORDED_NOT_SENT")));
    }
    @PutMapping("/patients/{p}/targets") @Transactional Map<String,Object> targets(@AuthenticationPrincipal Security.Actor a,@PathVariable String p,@Valid @RequestBody Target r) {
        care.access(a,p);if(!Set.of("DOCTOR","NUTRITIONIST").contains(a.role())) throw new ResponseStatusException(HttpStatus.FORBIDDEN,"Cần bác sĩ hoặc chuyên gia dinh dưỡng phê duyệt");
        if(r.fastingLow()>=r.fastingHigh() || r.mealCarbMin()>r.mealCarbMax() || r.mealKcalMin()>r.mealKcalMax()) throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Giới hạn nhỏ nhất phải nhỏ hơn giới hạn lớn nhất");
        care.db().queryForMap("SELECT id FROM patient_profiles WHERE id=? FOR UPDATE",p);
        int version=((Number)care.target(p).get("version")).intValue()+1;
        care.db().update("INSERT INTO glucose_targets VALUES (?,?,?,?,?,?,?,?,?,?,?,?)",CareService.id(),p,version,r.fastingLow(),r.fastingHigh(),r.postmealHigh(),r.mealCarbMin(),r.mealCarbMax(),r.mealKcalMin(),r.mealKcalMax(),a.id(),CareService.now());
        care.audit(a,p,"APPROVE_TARGET_V"+version);return care.target(p);
    }
    @GetMapping("/foods") List<Map<String,Object>> foods() {return care.nutrition().foods();}
    @PostMapping("/patients/{p}/meal-plans") Map<String,Object> recommend(@AuthenticationPrincipal Security.Actor a,@PathVariable String p) {return care.recommendations(a,p);}
    @PostMapping("/patients/{p}/meal-logs") Map<String,Object> log(@AuthenticationPrincipal Security.Actor a,@PathVariable String p,@Valid @RequestBody Meal r) {return care.logMeal(a,p,r);}
    @GetMapping("/patients/{p}/meal-logs") List<Map<String,Object>> logs(@AuthenticationPrincipal Security.Actor a,@PathVariable String p) {
        care.access(a,p);var logs=care.db().queryForList("SELECT * FROM meal_logs WHERE patient_id=? ORDER BY started_at DESC LIMIT 100",p);
        for(var log:logs) {log.put("nutrition",care.decode(log.remove("payload")));log.put("readings",care.db().queryForList("SELECT g.*,l.phase FROM meal_glucose_links l JOIN glucose_readings g ON g.id=l.reading_id WHERE l.meal_id=? ORDER BY measured_at",log.get("id")));}return logs;
    }
    @PostMapping("/patients/{p}/demo/step") Map<String,Object> step(@AuthenticationPrincipal Security.Actor a,@PathVariable String p,@Valid @RequestBody Simulation r) {
        requireDemo(); double[] values=switch(r.scenario()) {case "normal"->new double[]{112,125,158,174,151,128};case "low"->new double[]{65,65,65,65,65,65};case "critical"->new double[]{48,48,48,48,48,48};default->throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Kịch bản không hợp lệ");};
        Instant at=r.startedAt().minus(Duration.ofMinutes((5-r.step())*30L));
        return care.reading(a,p,new Reading(values[r.step()],"mg/dL",at,r.step()==0?"PRE_MEAL":"POST_MEAL","SIMULATOR","VALID","",false,"demo-"+r.runId()+"-"+r.scenario()+"-"+r.step()),true);
    }
    @DeleteMapping("/patients/{p}/demo") @Transactional void reset(@AuthenticationPrincipal Security.Actor a,@PathVariable String p) {
        requireDemo();care.access(a,p);
        care.db().queryForMap("SELECT id FROM patient_profiles WHERE id=? FOR UPDATE",p);
        care.db().update("DELETE FROM notification_deliveries WHERE alert_id IN (SELECT id FROM alerts WHERE reading_id IN (SELECT id FROM glucose_readings WHERE patient_id=? AND source='SIMULATOR'))",p);
        care.db().update("DELETE FROM meal_glucose_links WHERE reading_id IN (SELECT id FROM glucose_readings WHERE patient_id=? AND source='SIMULATOR')",p);
        care.db().update("DELETE FROM alerts WHERE reading_id IN (SELECT id FROM glucose_readings WHERE patient_id=? AND source='SIMULATOR')",p);
        care.db().update("DELETE FROM glucose_readings WHERE patient_id=? AND source='SIMULATOR'",p);care.audit(a,p,"RESET_SIMULATOR");
    }
    void requireDemo() {if(!demo) throw new ResponseStatusException(HttpStatus.NOT_FOUND,"Demo không bật ở môi trường này");}
}
