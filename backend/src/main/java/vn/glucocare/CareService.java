package vn.glucocare;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.*;
import java.util.*;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
class CareService {
    final JdbcTemplate db;
    final ObjectMapper json;
    final NutritionGateway nutrition;
    final NotificationService notifications;
    CareService(JdbcTemplate db,ObjectMapper json,NutritionGateway nutrition,NotificationService notifications) { this.db=db;this.json=json;this.nutrition=nutrition;this.notifications=notifications; }
    JdbcTemplate db() { return db; }
    NutritionGateway nutrition() { return nutrition; }
    static String id() { return UUID.randomUUID().toString(); }
    static OffsetDateTime now() { return OffsetDateTime.now(ZoneOffset.UTC); }
    void access(Security.Actor a,String patient) {
        boolean own=a.role().equals("PATIENT") && a.id().equals(patient);
        boolean clinician=Set.of("DOCTOR","NUTRITIONIST").contains(a.role()) && Objects.requireNonNull(db.queryForObject("SELECT COUNT(*) FROM care_assignments WHERE clinician_id=? AND patient_id=?",Integer.class,a.id(),patient))>0;
        if (!own && !clinician && !a.role().equals("ADMIN")) throw new ResponseStatusException(HttpStatus.FORBIDDEN,"Bạn không được phân quyền cho bệnh nhân này");
        if (Objects.requireNonNull(db.queryForObject("SELECT COUNT(*) FROM patient_profiles WHERE id=?",Integer.class,patient))==0) throw new ResponseStatusException(HttpStatus.NOT_FOUND,"Không tìm thấy bệnh nhân");
    }
    void audit(Security.Actor a,@org.springframework.lang.Nullable String patient,String action) { audit(a,patient,action,null); }
    void audit(Security.Actor a,@org.springframework.lang.Nullable String patient,String action,@org.springframework.lang.Nullable String details) { db.update("INSERT INTO audit_logs (id,actor_id,patient_id,action,created_at,details) VALUES (?,?,?,?,?,?)",id(),a.id(),patient,action,now(),details); }
    Map<String,Object> target(String p) { return db.queryForMap("SELECT * FROM glucose_targets WHERE patient_id=? ORDER BY version DESC LIMIT 1",p); }
    static double number(Map<String,Object> m,String k) { return ((Number)m.get(k)).doubleValue(); }
    String encode(Object o) { try { return json.writeValueAsString(o); } catch(Exception e) {throw new IllegalStateException(e);} }
    Map<String,Object> decode(Object o) { try { return json.readValue(o.toString(),new TypeReference<Map<String,Object>>(){}); } catch(Exception e) {throw new IllegalStateException(e);} }
    Map<String,Object> profile(Security.Actor a,String p) {
        access(a,p); audit(a,p,"VIEW_PROFILE");
        var result=new LinkedHashMap<>(db.queryForMap("SELECT p.*,u.name,u.email FROM patient_profiles p JOIN users u ON u.id=p.id WHERE p.id=?",p));
        result.put("target",target(p)); return result;
    }
    @Transactional Map<String,Object> reading(Security.Actor a,String p,ApiController.Reading r, boolean simulator) {
        access(a,p);
        r=new ApiController.Reading(r.value(),r.unit(),r.measuredAt().truncatedTo(java.time.temporal.ChronoUnit.MILLIS),r.context(),r.source(),r.quality(),r.symptoms(),r.needsAssistance(),r.idempotencyKey());
        if (r.measuredAt().isAfter(Instant.now().plusSeconds(60)) || r.measuredAt().isBefore(Instant.now().minus(Duration.ofDays(3650)))) throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Thời điểm đo không hợp lệ");
        if (!Set.of("FASTING","PRE_MEAL","POST_MEAL","BEDTIME","RANDOM").contains(r.context()) || !Set.of("MANUAL","SMBG","CGM","SIMULATOR").contains(r.source()) || !Set.of("VALID","SUSPECT").contains(r.quality())) throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Bối cảnh, nguồn hoặc chất lượng không hợp lệ");
        if (r.source().equals("SIMULATOR") && !simulator) throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Dữ liệu giả lập phải qua API demo");
        double value=switch(r.unit()) { case "mg/dL" -> r.value(); case "mmol/L" -> Math.round(r.value()*18.0182*10)/10.0; default -> throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Đơn vị phải là mg/dL hoặc mmol/L"); };
        if (!Double.isFinite(r.value()) || !Double.isFinite(value) || value<20 || value>600) throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Giá trị ngoài khoảng nhập 20–600 mg/dL; kiểm tra lại thiết bị và tìm hỗ trợ nếu cần");
        // Serialize writes per patient so concurrent retries cannot create duplicate readings/alerts.
        db.queryForMap("SELECT id FROM patient_profiles WHERE id=? FOR UPDATE",p);
        var existing=db.queryForList("SELECT * FROM glucose_readings WHERE patient_id=? AND idempotency_key=?",p,r.idempotencyKey());
        if (!existing.isEmpty()) {
            var old=existing.get(0);
            if (Double.compare(number(old,"original_value"),r.value())!=0 || !old.get("original_unit").equals(r.unit()) || !old.get("context").equals(r.context()) || !old.get("source").equals(r.source()) || !old.get("quality").equals(r.quality()) || !old.get("symptoms").equals(r.symptoms()) || !old.get("needs_assistance").equals(r.needsAssistance()) || !((OffsetDateTime)old.get("measured_at")).toInstant().equals(r.measuredAt())) throw new ResponseStatusException(HttpStatus.CONFLICT,"Khóa bản ghi đã được dùng với dữ liệu khác");
            return old;
        }
        if (Objects.requireNonNull(db.queryForObject("SELECT COUNT(*) FROM glucose_readings WHERE patient_id=? AND measured_at=? AND value_mgdl=? AND source=?",Integer.class,p,r.measuredAt().atOffset(ZoneOffset.UTC),value,r.source()))>0) throw new ResponseStatusException(HttpStatus.CONFLICT,"Lần đo đã tồn tại");
        String rid=id(); var at=r.measuredAt().atOffset(ZoneOffset.UTC);
        db.update("INSERT INTO glucose_readings VALUES (?,?,?,?,?,?,?,?,?,?,?,?,?)",rid,p,value,r.value(),r.unit(),at,r.context(),r.source(),r.quality(),r.symptoms(),r.needsAssistance(),r.idempotencyKey(),now());
        var t=target(p);
        var alert=AlertRules.evaluate(value,r.context(),r.quality(),r.needsAssistance(),!r.symptoms().isBlank(),r.measuredAt(),number(t,"fasting_low"),number(t,"fasting_high"),number(t,"postmeal_high"));
        if (alert!=null) {
            String aid=id();
            db.update("INSERT INTO alerts (id,patient_id,reading_id,target_id,severity,rule_code,message,status,created_at,updated_at) VALUES (?,?,?,?,?,?,?,?,?,?)",aid,p,rid,t.get("id"),alert.severity(),alert.code(),alert.message(),"PENDING",now(),now());
            // Do not send simulator, suspect or historical readings as live notifications.
            if(!simulator&&r.quality().equals("VALID")&&!r.measuredAt().isBefore(Instant.now().minusSeconds(1800)))notifications.enqueue(aid,p);
        }
        linkReading(p,rid,r.measuredAt()); audit(a,p,"CREATE_READING");
        return db.queryForMap("SELECT * FROM glucose_readings WHERE id=?",rid);
    }
    void linkReading(String p,String rid,Instant at) {
        var meals=db.queryForList("SELECT id,started_at FROM meal_logs WHERE patient_id=? AND started_at BETWEEN ? AND ? ORDER BY started_at DESC,id DESC",p,at.minus(Duration.ofHours(2)).atOffset(ZoneOffset.UTC),at.plus(Duration.ofMinutes(30)).atOffset(ZoneOffset.UTC));
        for(var m:meals) {
            Instant start=((OffsetDateTime)m.get("started_at")).toInstant(); Duration elapsed=Duration.between(start,at);
            if (mealWindow(elapsed)) {
                db.update("INSERT INTO meal_glucose_links VALUES (?,?,?)",m.get("id"),rid,elapsed.isNegative()||elapsed.isZero()?"BEFORE":"AFTER"); break;
            }
        }
    }
    static boolean mealWindow(Duration elapsed) {
        return (elapsed.compareTo(Duration.ofMinutes(-30))>=0 && elapsed.compareTo(Duration.ZERO)<=0)
            || (elapsed.compareTo(Duration.ofMinutes(60))>=0 && elapsed.compareTo(Duration.ofMinutes(120))<=0);
    }
    @Transactional Map<String,Object> recommendations(Security.Actor a,String p) {
        access(a,p); var profile=db.queryForMap("SELECT * FROM patient_profiles WHERE id=?",p); var t=target(p);
        if (!profile.get("conditions").toString().isBlank()) throw new ResponseStatusException(HttpStatus.UNPROCESSABLE_ENTITY,"Bệnh nền cần chuyên gia duyệt riêng trước khi tạo khẩu phần");
        var req=new LinkedHashMap<String,Object>();
        req.put("carb_min",t.get("meal_carb_min"));req.put("carb_max",t.get("meal_carb_max"));
        req.put("kcal_min",t.get("meal_kcal_min"));req.put("kcal_max",t.get("meal_kcal_max"));
        req.put("allergies",Arrays.stream(profile.get("allergies").toString().split(",")).filter(s->!s.isBlank()).toList());
        var response=nutrition.call("/recommend",req); var plans=(List<?>)response.get("plans"); var result=new ArrayList<Map<String,Object>>();
        for(Object o:plans) { var plan=new LinkedHashMap<>(decode(encode(o))); String mid=id();plan.put("id",mid);
            db.update("INSERT INTO meal_plans VALUES (?,?,?,?,?)",mid,p,t.get("id"),encode(plan),now()); result.add(plan);
        }
        audit(a,p,"GENERATE_MEAL_PLANS"); return Map.of("plans",result,"message",response.get("message"));
    }
    @Transactional Map<String,Object> logMeal(Security.Actor a,String p,ApiController.Meal r) {
        access(a,p);
        r=new ApiController.Meal(r.planId(),r.startedAt().truncatedTo(java.time.temporal.ChronoUnit.MILLIS),r.items(),r.notes());
        // Serialize with reading creation so overlap resolution is independent of input order.
        db.queryForMap("SELECT id FROM patient_profiles WHERE id=? FOR UPDATE",p);
        if(r.startedAt().isAfter(Instant.now().plusSeconds(60)) || r.startedAt().isBefore(Instant.now().minus(Duration.ofDays(365)))) throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Thời điểm ăn không hợp lệ");
        var plans=db.queryForList("SELECT * FROM meal_plans WHERE id=? AND patient_id=?",r.planId(),p);
        if(plans.isEmpty()) throw new ResponseStatusException(HttpStatus.NOT_FOUND,"Không tìm thấy kế hoạch của bệnh nhân");
        var profile=db.queryForMap("SELECT allergies FROM patient_profiles WHERE id=?",p);
        var calculationRequest=new LinkedHashMap<String,Object>();
        calculationRequest.put("items",r.items());calculationRequest.put("allergies",Arrays.stream(profile.get("allergies").toString().split(",")).filter(s->!s.isBlank()).toList());
        // Use the immutable food snapshot from the generated plan, even if the catalog changes later.
        Object snapshot=decode(plans.get(0).get("payload")).get("items");
        if(snapshot instanceof List<?> foods && !foods.isEmpty() && foods.stream().allMatch(o->o instanceof Map<?,?> m && m.containsKey("carbs") && m.containsKey("basis_grams"))){
            var ids=foods.stream().map(o->{var m=(Map<?,?>)o;return String.valueOf(m.containsKey("food_id")?m.get("food_id"):m.get("id"));}).toList();
            if(r.items().stream().anyMatch(item->!ids.contains(item.food_id())))throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Chỉ điều chỉnh lượng của món trong kế hoạch đã chọn");
            calculationRequest.put("catalog",foods);
        }
        var calculation=nutrition.call("/calculate",calculationRequest);
        var t=target(p); double carbs=number(calculation,"carbs"), kcal=number(calculation,"kcal");
        calculation.put("within_target",carbs>=number(t,"meal_carb_min") && carbs<=number(t,"meal_carb_max") && kcal>=number(t,"meal_kcal_min") && kcal<=number(t,"meal_kcal_max"));
        String mid=id(); db.update("INSERT INTO meal_logs VALUES (?,?,?,?,?,?,?)",mid,p,r.planId(),r.startedAt().atOffset(ZoneOffset.UTC),encode(calculation),r.notes(),now());
        var readings=db.queryForList("SELECT id,measured_at FROM glucose_readings WHERE patient_id=? AND measured_at BETWEEN ? AND ? ORDER BY measured_at",p,r.startedAt().minusSeconds(1800).atOffset(ZoneOffset.UTC),r.startedAt().plusSeconds(7200).atOffset(ZoneOffset.UTC));
        for(var reading:readings) {
            String rid=reading.get("id").toString();
            db.update("DELETE FROM meal_glucose_links WHERE reading_id=?",rid);
            linkReading(p,rid,((OffsetDateTime)reading.get("measured_at")).toInstant());
        }
        audit(a,p,"LOG_MEAL"); return Map.of("id",mid,"nutrition",calculation,"reminder_at",r.startedAt().plusSeconds(7200));
    }
}
