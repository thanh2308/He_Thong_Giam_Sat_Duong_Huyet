package vn.glucocare;

import java.util.*;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

@Service
class FoodCatalog {
    private final JdbcTemplate db; private final ObjectMapper json;
    FoodCatalog(JdbcTemplate db,ObjectMapper json){this.db=db;this.json=json;}
    Map<String,Object> decode(Object payload){try{return json.readValue(payload.toString(),new TypeReference<Map<String,Object>>(){});}catch(Exception e){throw new IllegalStateException("Invalid food catalog payload");}}
    List<Map<String,Object>> overlay(List<Map<String,Object>> reference){
        var foods=new LinkedHashMap<String,Map<String,Object>>();for(var food:reference)foods.put(food.get("id").toString(),food);
        for(var row:db.queryForList("SELECT f.payload,f.version FROM food_catalog_versions f WHERE f.state='SOURCE_REVIEWED' AND NOT EXISTS (SELECT 1 FROM food_catalog_versions n WHERE n.food_id=f.food_id AND n.state='SOURCE_REVIEWED' AND n.version>f.version)")){
            var food=decode(row.get("payload"));food.put("catalog_version",row.get("version"));food.put("provenance_status","SOURCE_REVIEWED_NOT_CLINICAL_APPROVAL");foods.put(food.get("id").toString(),food);
        }
        return new ArrayList<>(foods.values());
    }
}
