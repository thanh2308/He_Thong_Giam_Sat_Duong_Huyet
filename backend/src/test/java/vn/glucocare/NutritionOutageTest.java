package vn.glucocare;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.Instant;
import java.util.*;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;
import static org.hamcrest.Matchers.hasItem;

@SpringBootTest(properties={"spring.datasource.url=${TEST_DATABASE_URL:jdbc:h2:mem:outage;MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE;DB_CLOSE_DELAY=-1}","spring.datasource.username=${TEST_DATABASE_USER:sa}","spring.datasource.password=${TEST_DATABASE_PASSWORD:}","app.demo-enabled=true","app.demo-password=Demo@123456","app.nutrition-url=http://127.0.0.1:1"})
@AutoConfigureMockMvc
@Transactional
class NutritionOutageTest {
    @Autowired MockMvc mvc;@Autowired ObjectMapper json;
    @Test void realNutritionConnectionFailureDoesNotStopGlucoseAlerts()throws Exception{
        var login=mvc.perform(post("/api/v1/auth/login").contentType("application/json").content("{\"email\":\"patient.a@glucocare.vn\",\"password\":\"Demo@123456\"}")).andExpect(status().isOk()).andReturn();
        String token="Bearer "+json.readTree(login.getResponse().getContentAsString()).get("token").asText();
        mvc.perform(post("/api/v1/patients/patient-a/meal-plans").header("Authorization",token)).andExpect(status().isServiceUnavailable());
        var reading=Map.of("value",65,"unit","mg/dL","measuredAt",Instant.now().toString(),"context","PRE_MEAL","source","MANUAL","quality","VALID","symptoms","","needsAssistance",false,"idempotencyKey",UUID.randomUUID().toString());
        mvc.perform(post("/api/v1/patients/patient-a/readings").header("Authorization",token).contentType("application/json").content(json.writeValueAsString(reading))).andExpect(status().isOk());
        mvc.perform(get("/api/v1/patients/patient-a/alerts").header("Authorization",token)).andExpect(status().isOk()).andExpect(jsonPath("$[*].rule_code",hasItem("LOW_LEVEL_1")));
    }
}
