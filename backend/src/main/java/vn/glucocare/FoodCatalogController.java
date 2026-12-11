package vn.glucocare;

import java.util.*;
import java.net.URI;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import org.springframework.web.bind.annotation.*;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

@RestController @RequestMapping("/api/v1/admin/food-catalog")
class FoodCatalogController {
    private final CareService care;private final FoodCatalog catalog;
    FoodCatalogController(CareService care,FoodCatalog catalog){this.care=care;this.catalog=catalog;}
    record Food(@NotBlank @Size(max=150) String name,@NotBlank @Pattern(regexp="starch|protein|vegetable|fat") String group,
        @PositiveOrZero double carbs,@Positive double kcal,@PositiveOrZero double protein,@PositiveOrZero double fat,@PositiveOrZero double fiber,
        @NotNull @Size(max=30) List<@Pattern(regexp="soy|milk|egg|fish|shellfish|peanut|tree-nut|wheat|sesame") String> allergens,
        @NotBlank @Size(max=500) String preparation,@NotBlank @Size(max=500) String source,@NotBlank @Size(max=1000) String sourceUrl,
        @NotNull @Size(max=150) String sourceRecordId,@NotNull @Size(max=100) String cultivar,@NotBlank @Size(max=500) String reason){}
    record Review(@NotBlank @Size(max=500) String reason){}
    void admin(Security.Actor a){if(!a.role().equals("ADMIN"))throw new ResponseStatusException(HttpStatus.FORBIDDEN,"Cần quyền quản trị dữ liệu");}
    @GetMapping List<Map<String,Object>> list(@AuthenticationPrincipal Security.Actor a){
        admin(a);var result=care.db().queryForList("SELECT f.* FROM food_catalog_versions f WHERE NOT EXISTS (SELECT 1 FROM food_catalog_versions n WHERE n.food_id=f.food_id AND n.version>f.version) ORDER BY f.food_id LIMIT 200");
        for(var row:result)row.put("food",catalog.decode(row.remove("payload")));return result;
    }
    @GetMapping("/{id}/versions") List<Map<String,Object>> versions(@AuthenticationPrincipal Security.Actor a,@PathVariable String id){
        admin(a);var rows=care.db().queryForList("SELECT * FROM food_catalog_versions WHERE food_id=? ORDER BY version DESC LIMIT 100",id);
        for(var row:rows)row.put("food",catalog.decode(row.remove("payload")));return rows;
    }
    @PostMapping("/{id}/versions") @Transactional Map<String,Object> create(@AuthenticationPrincipal Security.Actor a,@PathVariable String id,@Valid @RequestBody Food input){
        admin(a);if(!id.matches("[a-z0-9-]{1,60}"))throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Mã thực phẩm không hợp lệ");
        for(double n:new double[]{input.carbs(),input.kcal(),input.protein(),input.fat(),input.fiber()})if(!Double.isFinite(n)||n>1000)throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Dinh dưỡng phải hữu hạn, trong khoảng 0–1000 mỗi 100g");
        if(input.carbs()>100||input.protein()>100||input.fat()>100||input.fiber()>100)throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Thành phần tính bằng gram không vượt quá 100g trên 100g thực phẩm");
        URI uri;try{uri=URI.create(input.sourceUrl());}catch(Exception e){throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Nguồn không hợp lệ");}
        if(!"https".equalsIgnoreCase(uri.getScheme())||uri.getHost()==null||uri.getUserInfo()!=null)throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Nguồn cần URL HTTPS hợp lệ");
        // Serialize catalog creation/versioning across administrators using the same stable DB lock.
        care.db().queryForList("SELECT id FROM users WHERE role='ADMIN' ORDER BY id FOR UPDATE");
        if(care.db().queryForObject("SELECT COUNT(*) FROM food_catalog WHERE id=?",Integer.class,id)==0)care.db().update("INSERT INTO food_catalog VALUES (?,?)",id,CareService.now());
        int version=care.db().queryForObject("SELECT COALESCE(MAX(version),0)+1 FROM food_catalog_versions WHERE food_id=?",Integer.class,id);
        var food=new LinkedHashMap<String,Object>();food.put("id",id);food.put("name",input.name());food.put("group",input.group());food.put("carbs",input.carbs());food.put("kcal",input.kcal());food.put("protein",input.protein());food.put("fat",input.fat());food.put("fiber",input.fiber());food.put("allergens",input.allergens());food.put("preparation",input.preparation());food.put("source",input.source());food.put("source_url",input.sourceUrl());food.put("source_record_id",input.sourceRecordId());food.put("cultivar",input.cultivar().isBlank()?"UNKNOWN":input.cultivar());food.put("basis_grams",100);food.put("carbohydrate_definition","AVAILABLE_TOTAL_MINUS_FIBER");food.put("reference_only",true);
        care.db().update("INSERT INTO food_catalog_versions (food_id,version,payload,state,reason,created_by,created_at) VALUES (?,?,?,'DRAFT',?,?,?)",id,version,care.encode(food),input.reason(),a.id(),CareService.now());
        care.audit(a,null,"CREATE_FOOD_VERSION",care.encode(Map.of("food_id",id,"version",version)));return Map.of("id",id,"version",version,"state","DRAFT");
    }
    @PostMapping("/{id}/{version}/review") @Transactional Map<String,Object> review(@AuthenticationPrincipal Security.Actor a,@PathVariable String id,@PathVariable int version,@Valid @RequestBody Review input){
        admin(a);var rows=care.db().queryForList("SELECT * FROM food_catalog_versions WHERE food_id=? AND version=? FOR UPDATE",id,version);
        if(rows.isEmpty())throw new ResponseStatusException(HttpStatus.NOT_FOUND,"Không có phiên bản");var row=rows.get(0);
        if(!row.get("state").equals("DRAFT"))throw new ResponseStatusException(HttpStatus.CONFLICT,"Phiên bản đã được duyệt; tạo phiên bản mới để sửa");
        var food=catalog.decode(row.get("payload"));
        if(food.get("source_record_id").toString().isBlank())throw new ResponseStatusException(HttpStatus.UNPROCESSABLE_ENTITY,"Cần mã bản ghi nguồn cụ thể trước khi duyệt hồ sơ dữ liệu");
        food.put("reviewed_by",a.id());food.put("reviewed_at",CareService.now().toString());
        care.db().update("UPDATE food_catalog_versions SET state='SOURCE_REVIEWED',payload=?,reviewed_by=?,reviewed_at=?,reason=? WHERE food_id=? AND version=?",care.encode(food),a.id(),CareService.now(),input.reason(),id,version);
        care.audit(a,null,"REVIEW_FOOD_SOURCE",care.encode(Map.of("food_id",id,"version",version,"scope","SOURCE_DOCUMENTATION_NOT_CLINICAL_APPROVAL")));
        return Map.of("id",id,"version",version,"state","SOURCE_REVIEWED","clinical_approval",false);
    }
}
