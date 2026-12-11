package vn.glucocare;

import com.fasterxml.jackson.databind.*;
import java.time.*;
import java.util.*;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@SpringBootTest(properties={"spring.datasource.url=${TEST_DATABASE_URL:jdbc:h2:mem:test;MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE;DB_CLOSE_DELAY=-1}","spring.datasource.username=${TEST_DATABASE_USER:sa}","spring.datasource.password=${TEST_DATABASE_PASSWORD:}","app.demo-enabled=true","app.demo-password=Demo@123456"})
@AutoConfigureMockMvc
@org.springframework.transaction.annotation.Transactional
class ApiIntegrationTest {
    @Autowired MockMvc mvc; @Autowired ObjectMapper json; @Autowired CareService care;
    @MockitoBean NutritionGateway nutrition;
    String patientToken; String doctorToken;
    @BeforeEach void login() throws Exception { patientToken=token("patient.a@glucocare.vn");doctorToken=token("doctor@glucocare.vn"); }
    String token(String email) throws Exception {
        var result=mvc.perform(post("/api/v1/auth/login").contentType("application/json").content(json.writeValueAsString(Map.of("email",email,"password","Demo@123456")))).andExpect(status().isOk()).andReturn();
        return "Bearer "+json.readTree(result.getResponse().getContentAsString()).get("token").asText();
    }
    Map<String,Object> reading(double value,String unit) {return new LinkedHashMap<>(Map.of("value",value,"unit",unit,"measuredAt",Instant.now().truncatedTo(java.time.temporal.ChronoUnit.MILLIS).toString(),"context","PRE_MEAL","source","MANUAL","quality","VALID","symptoms","","needsAssistance",false,"idempotencyKey",UUID.randomUUID().toString()));}
    ResultActions save(Map<String,Object> r) throws Exception {return mvc.perform(post("/api/v1/patients/patient-a/readings").header("Authorization",patientToken).contentType("application/json").content(json.writeValueAsString(r)));}
    @Test void unauthenticatedAndCrossPatientRequestsAreDenied() throws Exception {
        mvc.perform(get("/api/v1/patients")).andExpect(status().isUnauthorized());
        for(String suffix:new String[]{"","/readings","/alerts","/meal-logs"}) mvc.perform(get("/api/v1/patients/patient-b"+suffix).header("Authorization",patientToken)).andExpect(status().isForbidden());
        mvc.perform(post("/api/v1/patients/patient-b/meal-plans").header("Authorization",patientToken)).andExpect(status().isForbidden());
    }
    @Test void assignedDoctorCanSeeBothPatients() throws Exception {mvc.perform(get("/api/v1/patients").header("Authorization",doctorToken)).andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(2));}
    @Test void convertsMmolAndPreservesOriginalUnit() throws Exception {save(reading(6.1,"mmol/L")).andExpect(status().isOk()).andExpect(jsonPath("$.value_mgdl").value(109.9)).andExpect(jsonPath("$.original_unit").value("mmol/L"));}
    @Test void duplicateRequestsDoNotCreateSecondReading() throws Exception {
        var r=reading(110,"mg/dL");String first=save(r).andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        save(r).andExpect(status().isOk()).andExpect(jsonPath("$.id").value(json.readTree(first).get("id").asText()));
        r.put("value",111);save(r).andExpect(status().isConflict());
    }
    @Test void invalidTimeUnitSourceAndTextAreRejected() throws Exception {
        var future=reading(110,"mg/dL");future.put("measuredAt",Instant.now().plusSeconds(7200).toString());save(future).andExpect(status().isBadRequest());
        save(reading(110,"unknown")).andExpect(status().isBadRequest());
        var invalid=reading(110,"mg/dL");invalid.put("value","abc");save(invalid).andExpect(status().isBadRequest());
        invalid=reading(110,"mg/dL");invalid.put("source","SIMULATOR");save(invalid).andExpect(status().isBadRequest());
    }
    @Test void lowAlertAcknowledgementDoesNotResolveAndOnlyDoctorCanResolve() throws Exception {
        var response=save(reading(48,"mg/dL")).andExpect(status().isOk()).andReturn();String rid=json.readTree(response.getResponse().getContentAsString()).get("id").asText();
        var alert=care.db().queryForMap("SELECT * FROM alerts WHERE reading_id=?",rid);assertEquals("LOW_LEVEL_2",alert.get("rule_code"));
        String route="/api/v1/patients/patient-a/alerts/"+alert.get("id");
        mvc.perform(patch(route).header("Authorization",patientToken).contentType("application/json").content("{\"status\":\"ACKNOWLEDGED\"}")).andExpect(status().isOk()).andExpect(jsonPath("$.status").value("ACKNOWLEDGED"));
        mvc.perform(patch(route).header("Authorization",patientToken).contentType("application/json").content("{\"status\":\"RESOLVED\"}")).andExpect(status().isConflict());
        mvc.perform(patch(route).header("Authorization",doctorToken).contentType("application/json").content("{\"status\":\"RESOLVED\"}")).andExpect(status().isOk());
    }
    @Test void targetsRequireClinicalRoleAndKeepVersions() throws Exception {
        String body="{\"fastingLow\":80,\"fastingHigh\":130,\"postmealHigh\":180,\"mealCarbMin\":40,\"mealCarbMax\":65,\"mealKcalMin\":400,\"mealKcalMax\":650}";
        mvc.perform(put("/api/v1/patients/patient-a/targets").header("Authorization",patientToken).contentType("application/json").content(body)).andExpect(status().isForbidden());
        int before=((Number)care.target("patient-a").get("version")).intValue();
        mvc.perform(put("/api/v1/patients/patient-a/targets").header("Authorization",doctorToken).contentType("application/json").content(body)).andExpect(status().isOk()).andExpect(jsonPath("$.version").value(before+1));
        assertTrue(care.db().queryForObject("SELECT COUNT(*) FROM glucose_targets WHERE patient_id='patient-a'",Integer.class)>1);
    }
    @Test void demoResetPreservesManualData() throws Exception {
        String rid=json.readTree(save(reading(112,"mg/dL")).andReturn().getResponse().getContentAsString()).get("id").asText();
        mvc.perform(delete("/api/v1/patients/patient-a/demo").header("Authorization",patientToken)).andExpect(status().isOk());
        assertEquals(1,care.db().queryForObject("SELECT COUNT(*) FROM glucose_readings WHERE id=?",Integer.class,rid));
    }
    @Test void mealLogsRecomputeAndLinkReadingsInBothDirections() throws Exception {
        var plan=new LinkedHashMap<String,Object>(Map.of("name","Test plan","items",List.of(Map.of("food_id","rice","grams",100))));
        when(nutrition.call(eq("/recommend"),any())).thenReturn(Map.of("plans",List.of(plan),"message","test"));
        var response=mvc.perform(post("/api/v1/patients/patient-a/meal-plans").header("Authorization",patientToken)).andExpect(status().isOk()).andReturn();
        String planId=json.readTree(response.getResponse().getContentAsString()).get("plans").get(0).get("id").asText();
        when(nutrition.call(eq("/calculate"),any())).thenReturn(new LinkedHashMap<>(Map.of("carbs",35.97,"kcal",184.5,"items",List.of(Map.of("food_id","rice","grams",150)))));
        Instant start=Instant.now().minus(Duration.ofHours(30)).truncatedTo(java.time.temporal.ChronoUnit.MILLIS);
        var before=reading(112,"mg/dL");before.put("measuredAt",start.minusSeconds(60).toString());save(before).andExpect(status().isOk());
        var meal=mvc.perform(post("/api/v1/patients/patient-a/meal-logs").header("Authorization",patientToken).contentType("application/json").content(json.writeValueAsString(Map.of("planId",planId,"startedAt",start.toString(),"items",List.of(Map.of("food_id","rice","grams",150)),"notes","vận động nhẹ")))).andExpect(status().isOk()).andExpect(jsonPath("$.nutrition.carbs").value(35.97)).andReturn();
        String mid=json.readTree(meal.getResponse().getContentAsString()).get("id").asText();
        var after=reading(158,"mg/dL");after.put("measuredAt",start.plusSeconds(5300).toString());save(after).andExpect(status().isOk());
        assertEquals(2,care.db().queryForObject("SELECT COUNT(*) FROM meal_glucose_links WHERE meal_id=?",Integer.class,mid));
        verify(nutrition).call(eq("/calculate"),argThat(arg->arg.toString().contains("150.0")));
    }
    @Test void simulatorTimelineRetriesAndResetKeepOtherSourcesMealsAndPatients() throws Exception {
        Instant anchor=Instant.now().minus(Duration.ofHours(48)).truncatedTo(java.time.temporal.ChronoUnit.MILLIS);
        Instant mealAt=anchor.minus(Duration.ofMinutes(150));
        String mealId=CareService.id(),planId=CareService.id(),runId=CareService.id();
        care.db().update("INSERT INTO meal_plans VALUES (?,?,?,?,?)",planId,"patient-a","target-patient-a","{}",CareService.now());
        care.db().update("INSERT INTO meal_logs VALUES (?,?,?,?,?,?,?)",mealId,"patient-a",planId,mealAt.atOffset(ZoneOffset.UTC),"{}","Simulator timeline fixture",CareService.now());
        List<String> retained=new ArrayList<>();
        for(String source:List.of("MANUAL","SMBG","CGM")) {
            var input=reading(112,"mg/dL");input.put("source",source);input.put("measuredAt",mealAt.minusSeconds(60).toString());
            retained.add(json.readTree(save(input).andExpect(status().isOk()).andReturn().getResponse().getContentAsString()).get("id").asText());
        }
        int other=care.db().queryForObject("SELECT COUNT(*) FROM glucose_readings WHERE patient_id='patient-b'",Integer.class);
        double[] values={112,125,158,174,151,128};
        for(int step=0;step<6;step++) {
            String body=json.writeValueAsString(Map.of("step",step,"runId",runId,"startedAt",anchor.toString(),"scenario","normal"));
            var response=mvc.perform(post("/api/v1/patients/patient-a/demo/step").header("Authorization",patientToken).contentType("application/json").content(body)).andExpect(status().isOk()).andExpect(jsonPath("$.value_mgdl").value(values[step])).andReturn();
            var point=json.readTree(response.getResponse().getContentAsString());
            assertEquals(anchor.minus(Duration.ofMinutes((5-step)*30L)),Instant.parse(point.get("measured_at").asText()));
            mvc.perform(post("/api/v1/patients/patient-a/demo/step").header("Authorization",patientToken).contentType("application/json").content(body)).andExpect(status().isOk()).andExpect(jsonPath("$.id").value(point.get("id").asText()));
        }
        assertEquals(7,care.db().queryForObject("SELECT COUNT(*) FROM meal_glucose_links WHERE meal_id=?",Integer.class,mealId));
        for(String scenario:List.of("low","critical")) {
            String body=json.writeValueAsString(Map.of("step",0,"runId",runId,"startedAt",anchor.toString(),"scenario",scenario));
            var response=mvc.perform(post("/api/v1/patients/patient-a/demo/step").header("Authorization",patientToken).contentType("application/json").content(body)).andExpect(status().isOk()).andReturn();
            String id=json.readTree(response.getResponse().getContentAsString()).get("id").asText();
            assertEquals(scenario.equals("low")?"LOW_LEVEL_1":"LOW_LEVEL_2",care.db().queryForObject("SELECT rule_code FROM alerts WHERE reading_id=?",String.class,id));
        }
        mvc.perform(delete("/api/v1/patients/patient-a/demo").header("Authorization",patientToken)).andExpect(status().isOk());
        assertEquals(0,care.db().queryForObject("SELECT COUNT(*) FROM glucose_readings WHERE patient_id='patient-a' AND source='SIMULATOR'",Integer.class));
        for(String id:retained)assertEquals(1,care.db().queryForObject("SELECT COUNT(*) FROM glucose_readings WHERE id=?",Integer.class,id));
        assertEquals(3,care.db().queryForObject("SELECT COUNT(*) FROM meal_glucose_links WHERE meal_id=?",Integer.class,mealId));
        assertEquals(1,care.db().queryForObject("SELECT COUNT(*) FROM meal_logs WHERE id=?",Integer.class,mealId));
        assertEquals(other,care.db().queryForObject("SELECT COUNT(*) FROM glucose_readings WHERE patient_id='patient-b'",Integer.class));
    }
    @Test void logoutRevokesSession() throws Exception {mvc.perform(post("/api/v1/auth/logout").header("Authorization",patientToken)).andExpect(status().isOk());mvc.perform(get("/api/v1/patients").header("Authorization",patientToken)).andExpect(status().isUnauthorized());}
    Map<String,Object> newPatient() {
        return new LinkedHashMap<>(Map.of("email",UUID.randomUUID()+"@example.test","initialPassword","Demo@123456",
            "profile",Map.of("name","Bệnh nhân mới","age",45,"heightCm",165,"weightKg",65,"medications","Theo đơn","conditions","","allergies"," SOY, soy "),
            "target",Map.of("fastingLow",80,"fastingHigh",130,"postmealHigh",180,"mealCarbMin",40,"mealCarbMax",65,"mealKcalMin",400,"mealKcalMax",650)));
    }
    @Test void doctorCreatesAssignedPatientAndPatientCannotCreateOrEditProfiles() throws Exception {
        var input=newPatient(); String body=json.writeValueAsString(input);
        mvc.perform(post("/api/v1/patients").header("Authorization",patientToken).contentType("application/json").content(body)).andExpect(status().isForbidden());
        var response=mvc.perform(post("/api/v1/patients").header("Authorization",doctorToken).contentType("application/json").content(body)).andExpect(status().isOk()).andExpect(jsonPath("$.allergies").value("soy")).andReturn();
        String id=json.readTree(response.getResponse().getContentAsString()).get("id").asText();
        mvc.perform(get("/api/v1/patients/"+id).header("Authorization",doctorToken)).andExpect(status().isOk());
        mvc.perform(get("/api/v1/patients/"+id).header("Authorization",patientToken)).andExpect(status().isForbidden());
        String details=json.writeValueAsString(input.get("profile"));
        mvc.perform(put("/api/v1/patients/patient-a/profile").header("Authorization",patientToken).contentType("application/json").content(details)).andExpect(status().isForbidden());
        mvc.perform(put("/api/v1/patients/"+id+"/profile").header("Authorization",doctorToken).contentType("application/json").content(details)).andExpect(status().isOk());
        assertNotNull(token(input.get("email").toString()));
    }
    @Test void duplicateEmailAndInvalidAdultProfileAreRejected() throws Exception {
        var input=newPatient();input.put("profile",Map.of("name","Test","age",17,"heightCm",165,"weightKg",60,"medications","","conditions","","allergies",""));
        mvc.perform(post("/api/v1/patients").header("Authorization",doctorToken).contentType("application/json").content(json.writeValueAsString(input))).andExpect(status().isBadRequest());
        // Keep the intentional SQL constraint violation last: PostgreSQL correctly
        // aborts this test's outer transaction until its automatic rollback.
        input=newPatient();input.put("email","patient.a@glucocare.vn");
        mvc.perform(post("/api/v1/patients").header("Authorization",doctorToken).contentType("application/json").content(json.writeValueAsString(input))).andExpect(status().isConflict());
    }
    @Test void changingPasswordVerifiesCurrentPasswordAndRevokesAllSessions() throws Exception {
        String second=token("patient.a@glucocare.vn");
        mvc.perform(put("/api/v1/auth/password").header("Authorization",patientToken).contentType("application/json").content("{\"currentPassword\":\"wrong\",\"newPassword\":\"Changed@123456\"}")).andExpect(status().isBadRequest());
        mvc.perform(put("/api/v1/auth/password").header("Authorization",patientToken).contentType("application/json").content("{\"currentPassword\":\"Demo@123456\",\"newPassword\":\"Changed@123456\"}")).andExpect(status().isOk());
        for(String token:List.of(patientToken,second)) mvc.perform(get("/api/v1/auth/me").header("Authorization",token)).andExpect(status().isUnauthorized());
        mvc.perform(post("/api/v1/auth/login").contentType("application/json").content("{\"email\":\"patient.a@glucocare.vn\",\"password\":\"Changed@123456\"}")).andExpect(status().isOk());
    }
    @Test void idempotencyChecksSymptomsAssistanceAndOriginalUnit() throws Exception {
        var r=reading(110,"mg/dL"); save(r).andExpect(status().isOk());
        for (var entry:Map.<String,Object>of("symptoms","run tay","needsAssistance",true,"unit","mmol/L").entrySet()) {
            var changed=new LinkedHashMap<>(r);changed.put(entry.getKey(),entry.getValue());
            save(changed).andExpect(entry.getKey().equals("unit")?status().isBadRequest():status().isConflict());
        }
    }
    @Test void timezoneEquivalentRetriesUseSameInstant() throws Exception {
        var r=reading(113,"mg/dL"); var first=save(r).andExpect(status().isOk()).andReturn();
        r.put("measuredAt",Instant.parse(r.get("measuredAt").toString()).atOffset(ZoneOffset.ofHours(7)).toString());
        save(r).andExpect(status().isOk()).andExpect(jsonPath("$.id").value(json.readTree(first.getResponse().getContentAsString()).get("id").asText()));
    }
    @Test void onlyAssignedClinicalRolesCanResolve() throws Exception {
        String hash=care.db().queryForObject("SELECT password_hash FROM users WHERE id='patient-a'",String.class);
        care.db().update("INSERT INTO users (id,email,password_hash,name,role) VALUES (?,?,?,?,?)","admin-test","admin-test@glucocare.vn",hash,"Admin","ADMIN");
        care.db().update("INSERT INTO users (id,email,password_hash,name,role) VALUES (?,?,?,?,?)","nutrition-test","nutrition-test@glucocare.vn",hash,"Nutritionist","NUTRITIONIST");
        care.db().update("INSERT INTO care_assignments VALUES (?,?)","nutrition-test","patient-a");
        var response=save(reading(49,"mg/dL")).andExpect(status().isOk()).andReturn();
        String rid=json.readTree(response.getResponse().getContentAsString()).get("id").asText();
        String aid=care.db().queryForObject("SELECT id FROM alerts WHERE reading_id=?",String.class,rid);
        String route="/api/v1/patients/patient-a/alerts/"+aid;
        mvc.perform(patch(route).header("Authorization",patientToken).contentType("application/json").content("{\"status\":\"ACKNOWLEDGED\"}")).andExpect(status().isOk());
        mvc.perform(patch(route).header("Authorization",token("admin-test@glucocare.vn")).contentType("application/json").content("{\"status\":\"RESOLVED\"}")).andExpect(status().isConflict());
        mvc.perform(patch(route).header("Authorization",token("nutrition-test@glucocare.vn")).contentType("application/json").content("{\"status\":\"RESOLVED\"}")).andExpect(status().isOk());
    }
    @Test @org.springframework.transaction.annotation.Transactional(propagation=org.springframework.transaction.annotation.Propagation.NOT_SUPPORTED)
    void concurrentRetriesCreateOneReadingAndOneAlert() throws Exception {
        var r=reading(51,"mg/dL"); String input=json.writeValueAsString(r);
        var executor=java.util.concurrent.Executors.newFixedThreadPool(2);
        try {
            java.util.concurrent.Callable<String> send=()->{
                var result=mvc.perform(post("/api/v1/patients/patient-a/readings").header("Authorization",patientToken).contentType("application/json").content(input)).andExpect(status().isOk()).andReturn();
                return json.readTree(result.getResponse().getContentAsString()).get("id").asText();
            };
            var futures=executor.invokeAll(List.of(send,send));String first=futures.get(0).get();assertEquals(first,futures.get(1).get());
            assertEquals(1,care.db().queryForObject("SELECT COUNT(*) FROM alerts WHERE reading_id=?",Integer.class,first));
        } finally {executor.shutdownNow();}
    }
}
