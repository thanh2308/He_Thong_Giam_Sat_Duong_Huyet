package vn.glucocare;

import java.util.*;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;
import com.fasterxml.jackson.databind.ObjectMapper;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;
import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest(properties={"spring.datasource.url=${TEST_DATABASE_URL:jdbc:h2:mem:test;MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE;DB_CLOSE_DELAY=-1}","spring.datasource.username=${TEST_DATABASE_USER:sa}","spring.datasource.password=${TEST_DATABASE_PASSWORD:}","app.demo-enabled=true","app.demo-password=Demo@123456"})
@AutoConfigureMockMvc @Transactional
class FoodCatalogTest {
    @Autowired MockMvc mvc;@Autowired ObjectMapper json;@Autowired FoodCatalog catalog;
    String token(String email)throws Exception{
        var r=mvc.perform(post("/api/v1/auth/login").contentType("application/json").content(json.writeValueAsString(Map.of("email",email,"password","Demo@123456")))).andExpect(status().isOk()).andReturn();return "Bearer "+json.readTree(r.getResponse().getContentAsString()).get("token").asText();
    }
    Map<String,Object> food(String record){
        var f=new LinkedHashMap<String,Object>();f.put("name","Test reference only");f.put("group","starch");f.put("carbs",24);f.put("kcal",123);f.put("protein",2);f.put("fat",1);f.put("fiber",1);f.put("allergens",List.of());f.put("preparation","Fixture");f.put("source","Fixture - not real nutrition evidence");f.put("sourceUrl","https://example.test/fixture");f.put("sourceRecordId",record);f.put("cultivar","UNKNOWN");f.put("reason","Test transaction rolled back");return f;
    }
    @Test void draftDoesNotAffectOptimizerAndReviewIsVersioned()throws Exception{
        String admin=token("admin@glucocare.vn"),id="fixture-"+UUID.randomUUID();
        mvc.perform(post("/api/v1/admin/food-catalog/"+id+"/versions").header("Authorization",admin).contentType("application/json").content(json.writeValueAsString(food("fixture-record")))).andExpect(status().isOk()).andExpect(jsonPath("$.version").value(1));
        assertTrue(catalog.overlay(List.of()).isEmpty());
        mvc.perform(post("/api/v1/admin/food-catalog/"+id+"/1/review").header("Authorization",admin).contentType("application/json").content("{\"reason\":\"Fixture only\"}")).andExpect(status().isOk()).andExpect(jsonPath("$.clinical_approval").value(false));
        assertEquals(1,catalog.overlay(List.of()).size());
        mvc.perform(post("/api/v1/admin/food-catalog/"+id+"/versions").header("Authorization",admin).contentType("application/json").content(json.writeValueAsString(food("")))).andExpect(status().isOk()).andExpect(jsonPath("$.version").value(2));
        assertEquals(1,((Number)catalog.overlay(List.of()).get(0).get("catalog_version")).intValue());
        mvc.perform(post("/api/v1/admin/food-catalog/"+id+"/2/review").header("Authorization",admin).contentType("application/json").content("{\"reason\":\"Missing record\"}")).andExpect(status().isUnprocessableEntity());
    }
    @Test void patientCannotManageCatalogAndUnsafeSourceIsRejected()throws Exception{
        String patient=token("patient.a@glucocare.vn");
        mvc.perform(get("/api/v1/admin/food-catalog").header("Authorization",patient)).andExpect(status().isForbidden());
        var f=food("");f.put("sourceUrl","javascript:alert(1)");
        mvc.perform(post("/api/v1/admin/food-catalog/fixture/versions").header("Authorization",token("admin@glucocare.vn")).contentType("application/json").content(json.writeValueAsString(f))).andExpect(status().isBadRequest());
    }
}
