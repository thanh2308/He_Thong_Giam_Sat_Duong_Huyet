package vn.glucocare;

import java.time.*;
import java.util.*;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

/** Bounded history queries; existing /readings list remains compatible with mobile. */
@RestController
@RequestMapping("/api/v1/patients/{patient}/readings")
class ReadingController {
    private final CareService care;
    static final int EXPORT_LIMIT=10_000;
    ReadingController(CareService care){this.care=care;}
    private record Filter(String where,List<Object> values){}
    private Filter filter(String patient,Optional<Instant> from,Optional<Instant> to,String context,String source){
        if(from.isPresent()&&to.isPresent()&&from.get().isAfter(to.get()))throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Ngày bắt đầu phải trước ngày kết thúc");
        if(!context.isEmpty()&&!Set.of("FASTING","PRE_MEAL","POST_MEAL","BEDTIME","RANDOM").contains(context))throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Bối cảnh không hợp lệ");
        if(!source.isEmpty()&&!Set.of("MANUAL","SMBG","CGM","SIMULATOR").contains(source))throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Nguồn không hợp lệ");
        StringBuilder sql=new StringBuilder(" WHERE patient_id=?");var values=new ArrayList<Object>();values.add(patient);
        from.ifPresent(at->{sql.append(" AND measured_at>=?");values.add(at.atOffset(ZoneOffset.UTC));});
        to.ifPresent(at->{sql.append(" AND measured_at<=?");values.add(at.atOffset(ZoneOffset.UTC));});
        if(!context.isEmpty()){sql.append(" AND context=?");values.add(context);}
        if(!source.isEmpty()){sql.append(" AND source=?");values.add(source);}
        return new Filter(sql.toString(),values);
    }
    @GetMapping("/page") Map<String,Object> page(@AuthenticationPrincipal Security.Actor a,@PathVariable String patient,
        @RequestParam(defaultValue="0") int page,@RequestParam(defaultValue="20") int size,
        @RequestParam Optional<Instant> from,@RequestParam Optional<Instant> to,@RequestParam(defaultValue="") String context,@RequestParam(defaultValue="") String source){
        care.access(a,patient);AdminController.page(page,size);var f=filter(patient,from,to,context,source);
        long total=Objects.requireNonNull(care.db().queryForObject("SELECT COUNT(*) FROM glucose_readings"+f.where(),Long.class,f.values().toArray()));
        var values=new ArrayList<>(f.values());values.add(size);values.add((long)page*size);
        var items=care.db().queryForList("SELECT * FROM glucose_readings"+f.where()+" ORDER BY measured_at DESC,id DESC LIMIT ? OFFSET ?",values.toArray());
        care.audit(a,patient,"VIEW_READING_PAGE");return AdminController.paged(items,total,page,size);
    }
    @GetMapping(value="/export",produces="text/csv;charset=UTF-8") ResponseEntity<String> export(@AuthenticationPrincipal Security.Actor a,@PathVariable String patient,
        @RequestParam Optional<Instant> from,@RequestParam Optional<Instant> to,@RequestParam(defaultValue="") String context,@RequestParam(defaultValue="") String source){
        care.access(a,patient);var f=filter(patient,from,to,context,source);
        var values=new ArrayList<>(f.values());values.add(EXPORT_LIMIT+1);
        var rows=care.db().queryForList("SELECT measured_at,value_mgdl,context,source,quality FROM glucose_readings"+f.where()+" ORDER BY measured_at DESC,id DESC LIMIT ?",values.toArray());
        if(rows.size()>EXPORT_LIMIT)throw new ResponseStatusException(HttpStatus.UNPROCESSABLE_ENTITY,"Có quá 10.000 lần đo. Hãy thu hẹp bộ lọc trước khi xuất CSV.");
        var csv=new StringBuilder("\uFEFFThời gian,mg/dL,Bối cảnh,Nguồn,Chất lượng\r\n");
        var labels=Map.of("FASTING","Lúc đói","PRE_MEAL","Trước ăn","POST_MEAL","Sau ăn","BEDTIME","Trước ngủ","RANDOM","Bất kỳ");
        for(var row:rows){
            csv.append(String.join(",",csvCell(row.get("measured_at")),csvCell(row.get("value_mgdl")),csvCell(labels.getOrDefault(String.valueOf(row.get("context")),String.valueOf(row.get("context")))),csvCell(row.get("source")),csvCell(row.get("quality")))).append("\r\n");
        }
        care.audit(a,patient,"EXPORT_READINGS_CSV");
        return ResponseEntity.ok().header("Content-Disposition","attachment; filename=\"glucose-filtered.csv\"").header("Cache-Control","no-store").body(csv.toString());
    }
    private static String csvCell(Object value){return "\""+String.valueOf(value).replace("\"","\"\"")+"\"";}
    @GetMapping("/summary") Map<String,Object> summary(@AuthenticationPrincipal Security.Actor a,@PathVariable String patient,
        @RequestParam Optional<Instant> from,@RequestParam Optional<Instant> to,@RequestParam(defaultValue="") String context,@RequestParam(defaultValue="") String source){
        care.access(a,patient);var f=filter(patient,from,to,context,source);var target=care.target(patient);
        var values=new ArrayList<Object>(List.of(target.get("fasting_low"),target.get("postmeal_high"),target.get("fasting_high")));values.addAll(f.values());
        var summary=new LinkedHashMap<>(care.db().queryForMap("SELECT COUNT(*) AS total, COALESCE(SUM(CASE WHEN quality='VALID' THEN 1 ELSE 0 END),0) AS valid_count, AVG(CASE WHEN quality='VALID' THEN value_mgdl END) AS average_mgdl, MIN(CASE WHEN quality='VALID' THEN value_mgdl END) AS min_mgdl, MAX(CASE WHEN quality='VALID' THEN value_mgdl END) AS max_mgdl, COALESCE(SUM(CASE WHEN quality='VALID' AND value_mgdl>=? AND value_mgdl<=CASE WHEN context='POST_MEAL' THEN ? ELSE ? END THEN 1 ELSE 0 END),0) AS in_target_count, COALESCE(SUM(CASE WHEN quality='VALID' AND value_mgdl<70 THEN 1 ELSE 0 END),0) AS low_count FROM glucose_readings"+f.where(),values.toArray()));
        long valid=((Number)summary.get("valid_count")).longValue();
        summary.put("in_target_percent",valid==0?0:Math.round(((Number)summary.get("in_target_count")).doubleValue()/valid*1000)/10.0);
        summary.put("target_version",target.get("version"));summary.put("metric","READING_COUNT_NOT_CGM_TIME_IN_RANGE");
        return summary;
    }
}
