package vn.glucocare;

import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.util.*;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/v1/admin")
class AdminController {
    private final CareService care;
    private final BCryptPasswordEncoder encoder;
    AdminController(CareService care,BCryptPasswordEncoder encoder){this.care=care;this.encoder=encoder;}
    record CreateClinician(@NotBlank @Email @Size(max=200) String email,@NotBlank @Size(max=150) String name,
        @NotBlank String role,@NotBlank @Size(min=10,max=72) String initialPassword){}
    record AccountStatus(@NotNull Boolean enabled,@NotBlank @Size(max=300) String reason){}
    record Assignment(@NotBlank String clinicianId,@NotBlank String patientId){}
    private void admin(Security.Actor a){
        if(!a.role().equals("ADMIN"))throw new ResponseStatusException(HttpStatus.FORBIDDEN,"Chỉ quản trị viên được thực hiện thao tác này");
    }
    static void page(int page,int size){if(page<0||page>1000000||size<1||size>100)throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Trang phải từ 0; kích thước trang từ 1 đến 100");}
    static Map<String,Object> paged(List<Map<String,Object>> items,long total,int page,int size){return Map.of("items",items,"total",total,"page",page,"size",size,"totalPages",(total+size-1)/size);}
    @GetMapping("/users") Map<String,Object> users(@AuthenticationPrincipal Security.Actor a,@RequestParam(defaultValue="0") int page,@RequestParam(defaultValue="20") int size,@RequestParam(defaultValue="") String q,@RequestParam(defaultValue="") String role){
        admin(a);page(page,size);if(q.length()>150||(!role.isEmpty()&&!Set.of("ADMIN","DOCTOR","NUTRITIONIST","PATIENT").contains(role)))throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Bộ lọc không hợp lệ");
        String where=" WHERE (LOWER(name) LIKE ? OR LOWER(email) LIKE ?)"+(role.isEmpty()?"":" AND role=?");
        var values=new ArrayList<Object>(List.of("%"+q.toLowerCase(Locale.ROOT)+"%","%"+q.toLowerCase(Locale.ROOT)+"%"));if(!role.isEmpty())values.add(role);
        long total=Objects.requireNonNull(care.db().queryForObject("SELECT COUNT(*) FROM users"+where,Long.class,values.toArray()));
        values.add(size);values.add((long)page*size);
        return paged(care.db().queryForList("SELECT id,email,name,role,enabled FROM users"+where+" ORDER BY name,id LIMIT ? OFFSET ?",values.toArray()),total,page,size);
    }
    @PostMapping("/users") @Transactional Map<String,Object> create(@AuthenticationPrincipal Security.Actor a,@Valid @RequestBody CreateClinician r){
        admin(a);if(!Set.of("DOCTOR","NUTRITIONIST").contains(r.role()))throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Chỉ tạo tài khoản DOCTOR hoặc NUTRITIONIST tại đây");
        PatientController.validatePassword(r.initialPassword());String id=CareService.id();
        care.db().update("INSERT INTO users (id,email,password_hash,name,role) VALUES (?,?,?,?,?)",id,r.email().trim().toLowerCase(Locale.ROOT),encoder.encode(r.initialPassword()),r.name().trim(),r.role());
        care.audit(a,null,"CREATE_CLINICIAN",care.encode(Map.of("user_id",id,"role",r.role())));
        return care.db().queryForMap("SELECT id,email,name,role,enabled FROM users WHERE id=?",id);
    }
    @PatchMapping("/users/{id}/status") @Transactional Map<String,Object> status(@AuthenticationPrincipal Security.Actor a,@PathVariable String id,@Valid @RequestBody AccountStatus r){
        admin(a);if(id.equals(a.id()))throw new ResponseStatusException(HttpStatus.CONFLICT,"Không được tự khóa tài khoản đang quản trị");
        // Serialize administrator status changes and recheck that the caller remains active.
        care.db().queryForList("SELECT id FROM users WHERE role='ADMIN' ORDER BY id FOR UPDATE");
        if(!Boolean.TRUE.equals(care.db().queryForObject("SELECT enabled FROM users WHERE id=?",Boolean.class,a.id())))throw new ResponseStatusException(HttpStatus.FORBIDDEN,"Tài khoản quản trị đã bị khóa");
        var rows=care.db().queryForList("SELECT id,role FROM users WHERE id=? FOR UPDATE",id);
        if(rows.isEmpty())throw new ResponseStatusException(HttpStatus.NOT_FOUND,"Không tìm thấy tài khoản");
        care.db().update("UPDATE users SET enabled=? WHERE id=?",r.enabled(),id);
        if(!r.enabled())care.db().update("DELETE FROM sessions WHERE user_id=?",id);
        care.audit(a,rows.get(0).get("role").equals("PATIENT")?id:null,r.enabled()?"ENABLE_ACCOUNT":"DISABLE_ACCOUNT",care.encode(Map.of("user_id",id,"reason",r.reason().trim())));
        return care.db().queryForMap("SELECT id,email,name,role,enabled FROM users WHERE id=?",id);
    }
    @GetMapping("/assignments") List<Map<String,Object>> assignments(@AuthenticationPrincipal Security.Actor a){
        admin(a);return care.db().queryForList("SELECT c.clinician_id,c.patient_id,u.name AS clinician_name,u.role AS clinician_role,u.enabled AS clinician_enabled,p.name AS patient_name FROM care_assignments c JOIN users u ON u.id=c.clinician_id JOIN users p ON p.id=c.patient_id ORDER BY p.name,u.name");
    }
    @PostMapping("/assignments") @Transactional Map<String,Object> assign(@AuthenticationPrincipal Security.Actor a,@Valid @RequestBody Assignment r){
        admin(a);
        var clinicians=care.db().queryForList("SELECT role,enabled FROM users WHERE id=? FOR UPDATE",r.clinicianId());
        if(clinicians.isEmpty()||!Set.of("DOCTOR","NUTRITIONIST").contains(clinicians.get(0).get("role"))||!Boolean.TRUE.equals(clinicians.get(0).get("enabled")))throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Chuyên viên phải là bác sĩ/chuyên gia đang hoạt động");
        var patients=care.db().queryForList("SELECT id FROM patient_profiles WHERE id=? FOR UPDATE",r.patientId());
        if(patients.isEmpty())throw new ResponseStatusException(HttpStatus.NOT_FOUND,"Không tìm thấy bệnh nhân");
        if(Objects.requireNonNull(care.db().queryForObject("SELECT COUNT(*) FROM care_assignments WHERE clinician_id=? AND patient_id=?",Integer.class,r.clinicianId(),r.patientId()))==0){
            care.db().update("INSERT INTO care_assignments VALUES (?,?)",r.clinicianId(),r.patientId());
            care.audit(a,r.patientId(),"ASSIGN_CARE",care.encode(Map.of("clinician_id",r.clinicianId())));
        }
        return Map.of("clinician_id",r.clinicianId(),"patient_id",r.patientId());
    }
    @DeleteMapping("/assignments/{clinician}/{patient}") @Transactional void unassign(@AuthenticationPrincipal Security.Actor a,@PathVariable String clinician,@PathVariable String patient){
        admin(a);int count=care.db().update("DELETE FROM care_assignments WHERE clinician_id=? AND patient_id=?",clinician,patient);
        if(count==0)throw new ResponseStatusException(HttpStatus.NOT_FOUND,"Phân công không tồn tại");
        care.audit(a,patient,"REMOVE_CARE_ASSIGNMENT",care.encode(Map.of("clinician_id",clinician)));
    }
    @GetMapping("/audit") Map<String,Object> audit(@AuthenticationPrincipal Security.Actor a,@RequestParam(defaultValue="0") int page,@RequestParam(defaultValue="20") int size){
        admin(a);page(page,size);long total=Objects.requireNonNull(care.db().queryForObject("SELECT COUNT(*) FROM audit_logs",Long.class));
        return paged(care.db().queryForList("SELECT l.*,u.name AS actor_name FROM audit_logs l JOIN users u ON u.id=l.actor_id ORDER BY l.created_at DESC,l.id DESC LIMIT ? OFFSET ?",size,(long)page*size),total,page,size);
    }
}
