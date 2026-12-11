package vn.glucocare;

import java.util.*;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import org.springframework.web.bind.annotation.*;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/v1/notification-devices")
class NotificationController {
    private final CareService care;
    NotificationController(CareService care){this.care=care;}
    record Device(@NotBlank @Size(max=250) @Pattern(regexp="(Expo|Exponent)PushToken\\[[A-Za-z0-9_-]+\\]") String token){}
    @PostMapping @Transactional Map<String,Object> register(@AuthenticationPrincipal Security.Actor a,@RequestHeader("Authorization") String bearer,@Valid @RequestBody Device input){
        if(!a.role().equals("PATIENT"))throw new ResponseStatusException(HttpStatus.FORBIDDEN,"Chỉ ứng dụng bệnh nhân đăng ký thiết bị");
        // Same owner lock serializes registration across multiple devices.
        care.db().queryForObject("SELECT id FROM users WHERE id=? FOR UPDATE",String.class,a.id());
        String id=Security.hash(input.token());
        var existing=care.db().queryForList("SELECT user_id,enabled FROM notification_devices WHERE id=? FOR UPDATE",id);
        if(!existing.isEmpty()&&!existing.get(0).get("user_id").equals(a.id())){
            if(Boolean.TRUE.equals(existing.get(0).get("enabled")))throw new ResponseStatusException(HttpStatus.CONFLICT,"Thiết bị đang gắn với tài khoản khác; hãy tắt thông báo trong tài khoản đó trước");
            care.db().update("DELETE FROM notification_deliveries WHERE device_id=?",id);
        }
        if(existing.isEmpty()){
            if(care.db().queryForObject("SELECT COUNT(*) FROM notification_devices WHERE user_id=? AND enabled=TRUE",Integer.class,a.id())>=5)throw new ResponseStatusException(HttpStatus.CONFLICT,"Tối đa 5 thiết bị hoạt động");
            care.db().update("INSERT INTO notification_devices VALUES (?,?,?,?,TRUE,?)",id,a.id(),input.token(),Security.hash(bearer.substring(7)),CareService.now());
        }else care.db().update("UPDATE notification_devices SET user_id=?,session_hash=?,enabled=TRUE WHERE id=?",a.id(),Security.hash(bearer.substring(7)),id);
        care.audit(a,a.id(),"REGISTER_NOTIFICATION_DEVICE");return Map.of("id",id,"state","REGISTERED_NOT_DELIVERY_PROOF");
    }
    @DeleteMapping("/{id}") @Transactional void remove(@AuthenticationPrincipal Security.Actor a,@PathVariable String id){
        care.db().update("DELETE FROM notification_deliveries WHERE device_id IN (SELECT id FROM notification_devices WHERE id=? AND user_id=?)",id,a.id());
        care.db().update("DELETE FROM notification_devices WHERE id=? AND user_id=?",id,a.id());
        care.audit(a,a.role().equals("PATIENT")?a.id():null,"REMOVE_NOTIFICATION_DEVICE");
    }
    @GetMapping("/deliveries") List<Map<String,Object>> deliveries(@AuthenticationPrincipal Security.Actor a){
        return care.db().queryForList("SELECT n.id,n.alert_id,n.state,n.attempts,n.provider_code,n.updated_at FROM notification_deliveries n JOIN notification_devices d ON d.id=n.device_id WHERE d.user_id=? ORDER BY n.updated_at DESC LIMIT 50",a.id());
    }
}
