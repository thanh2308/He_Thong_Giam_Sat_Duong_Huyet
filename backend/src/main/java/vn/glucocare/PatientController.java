package vn.glucocare;

import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import org.springframework.http.HttpStatus;
import org.springframework.lang.NonNull;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/v1")
class PatientController {
    private final CareService care;
    private final BCryptPasswordEncoder encoder;
    PatientController(CareService care, BCryptPasswordEncoder encoder) {this.care=care;this.encoder=encoder;}
    record Details(@NonNull @NotBlank @Size(max=150) String name,@Min(18) @Max(120) int age,
        @Min(100) @Max(250) double heightCm,@Min(20) @Max(350) double weightKg,
        @NonNull @NotNull @Size(max=1000) String medications,@NonNull @NotNull @Size(max=1000) String conditions,
        @NonNull @NotNull @Size(max=1000) String allergies) {}
    record Create(@NonNull @NotBlank @Email @Size(max=200) String email,@NonNull @NotBlank @Size(min=10,max=72) String initialPassword,
        @NotNull @Valid Details profile,@NotNull @Valid ApiController.Target target) {}
    record Password(@NonNull @NotBlank @Size(max=100) String currentPassword,@NonNull @NotBlank @Size(min=10,max=72) String newPassword) {}
    private void clinician(Security.Actor a) {
        if(!Set.of("DOCTOR","NUTRITIONIST").contains(a.role())) throw new ResponseStatusException(HttpStatus.FORBIDDEN,"Cần vai trò chuyên môn");
    }
    static void validatePassword(String password) {
        if(password.getBytes(StandardCharsets.UTF_8).length>72) throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Mật khẩu không được vượt quá 72 byte UTF-8");
    }
    @SuppressWarnings("null") // Validated non-null input; JDK Stream/String methods lack Spring null annotations.
    private static String allergies(String input) {
        return String.join(",",Arrays.stream(input.toLowerCase(Locale.ROOT).split(",")).map(String::trim).filter(s->!s.isEmpty()).distinct().sorted().toList());
    }
    @PostMapping("/patients") @Transactional Map<String,Object> create(@AuthenticationPrincipal Security.Actor a,@Valid @RequestBody Create r) {
        if(!a.role().equals("DOCTOR")) throw new ResponseStatusException(HttpStatus.FORBIDDEN,"Chỉ bác sĩ được tạo hồ sơ bệnh nhân");
        validatePassword(r.initialPassword()); var t=r.target();
        if(t.fastingLow()>=t.fastingHigh() || t.mealCarbMin()>t.mealCarbMax() || t.mealKcalMin()>t.mealKcalMax()) throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Khoảng mục tiêu không hợp lệ");
        String patient=CareService.id(); var p=r.profile();
        care.db().update("INSERT INTO users (id,email,password_hash,name,role) VALUES (?,?,?,?,?)",patient,r.email().trim().toLowerCase(Locale.ROOT),encoder.encode(r.initialPassword()),p.name().trim(),"PATIENT");
        care.db().update("INSERT INTO patient_profiles VALUES (?,?,?,?,?,?,?,?)",patient,p.age(),p.heightCm(),p.weightKg(),"TYPE_2",p.medications().trim(),p.conditions().trim(),allergies(p.allergies()));
        care.db().update("INSERT INTO care_assignments VALUES (?,?)",a.id(),patient);
        care.db().update("INSERT INTO glucose_targets VALUES (?,?,?,?,?,?,?,?,?,?,?,?)",CareService.id(),patient,1,t.fastingLow(),t.fastingHigh(),t.postmealHigh(),t.mealCarbMin(),t.mealCarbMax(),t.mealKcalMin(),t.mealKcalMax(),a.id(),CareService.now());
        care.audit(a,patient,"CREATE_PATIENT");return care.profile(a,patient);
    }
    @PutMapping("/patients/{p}/profile") @Transactional Map<String,Object> update(@AuthenticationPrincipal Security.Actor a,@PathVariable String p,@Valid @RequestBody Details r) {
        care.access(a,p);clinician(a);
        care.db().queryForMap("SELECT id FROM patient_profiles WHERE id=? FOR UPDATE",p);
        care.db().update("UPDATE users SET name=? WHERE id=?",r.name().trim(),p);
        care.db().update("UPDATE patient_profiles SET age=?,height_cm=?,weight_kg=?,medications=?,conditions=?,allergies=? WHERE id=?",r.age(),r.heightCm(),r.weightKg(),r.medications().trim(),r.conditions().trim(),allergies(r.allergies()),p);
        care.audit(a,p,"UPDATE_PATIENT_PROFILE");return care.profile(a,p);
    }
    @PutMapping("/auth/password") @Transactional void password(@AuthenticationPrincipal Security.Actor a,@Valid @RequestBody Password r) {
        validatePassword(r.newPassword());
        String current=care.db().queryForObject("SELECT password_hash FROM users WHERE id=? FOR UPDATE",String.class,a.id());
        if(current==null || !encoder.matches(r.currentPassword(),current)) throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Mật khẩu hiện tại không đúng");
        if(r.currentPassword().equals(r.newPassword())) throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Mật khẩu mới phải khác mật khẩu hiện tại");
        care.db().update("UPDATE users SET password_hash=? WHERE id=?",encoder.encode(r.newPassword()),a.id());
        care.db().update("DELETE FROM sessions WHERE user_id=?",a.id());
        care.db().update("UPDATE notification_devices SET enabled=FALSE WHERE user_id=?",a.id());
        care.audit(a,a.role().equals("PATIENT")?a.id():null,"CHANGE_PASSWORD_REVOKE_SESSIONS");
    }
}
