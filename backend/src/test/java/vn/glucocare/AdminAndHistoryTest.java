package vn.glucocare;

import com.fasterxml.jackson.databind.*;
import java.time.*;
import java.util.*;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.*;
import org.springframework.transaction.annotation.Transactional;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;
import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest(properties={"spring.datasource.url=${TEST_DATABASE_URL:jdbc:h2:mem:test;MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE;DB_CLOSE_DELAY=-1}","spring.datasource.username=${TEST_DATABASE_USER:sa}","spring.datasource.password=${TEST_DATABASE_PASSWORD:}","app.demo-enabled=true","app.demo-password=Demo@123456"})
@AutoConfigureMockMvc
@Transactional
class AdminAndHistoryTest {
    @Autowired MockMvc mvc;@Autowired ObjectMapper json;@Autowired CareService care;
    String admin,patient,doctor;
    @BeforeEach void login()throws Exception{admin=token("admin@glucocare.vn");patient=token("patient.a@glucocare.vn");doctor=token("doctor@glucocare.vn");}
    String token(String email)throws Exception{
        var result=mvc.perform(post("/api/v1/auth/login").contentType("application/json").content(json.writeValueAsString(Map.of("email",email,"password","Demo@123456")))).andExpect(status().isOk()).andReturn();
        return "Bearer "+json.readTree(result.getResponse().getContentAsString()).get("token").asText();
    }
    @Test void administrationRequiresAdminAndNeverReturnsHashes()throws Exception{
        for(String p:new String[]{"/users","/assignments","/audit"}){
            mvc.perform(get("/api/v1/admin"+p).header("Authorization",patient)).andExpect(status().isForbidden());
            mvc.perform(get("/api/v1/admin"+p).header("Authorization",doctor)).andExpect(status().isForbidden());
        }
        mvc.perform(get("/api/v1/admin/users?size=2").header("Authorization",admin)).andExpect(status().isOk()).andExpect(jsonPath("$.items.length()").value(2)).andExpect(jsonPath("$.items[0].password_hash").doesNotExist());
        mvc.perform(get("/api/v1/admin/users?size=0").header("Authorization",admin)).andExpect(status().isBadRequest());
    }
    String clinician(String role)throws Exception{
        String email=UUID.randomUUID()+"@example.test";
        var result=mvc.perform(post("/api/v1/admin/users").header("Authorization",admin).contentType("application/json").content(json.writeValueAsString(Map.of("email",email,"name","Chuyên viên mới","role",role,"initialPassword","Demo@123456")))).andExpect(status().isOk()).andReturn();
        return json.readTree(result.getResponse().getContentAsString()).get("id").asText();
    }
    @Test void assignmentsGrantThenRevokeClinicalAccess()throws Exception{
        String id=clinician("NUTRITIONIST"), email=care.db().queryForObject("SELECT email FROM users WHERE id=?",String.class,id), session=token(email);
        String route="/api/v1/patients/patient-a";
        mvc.perform(get(route).header("Authorization",session)).andExpect(status().isForbidden());
        String input=json.writeValueAsString(Map.of("clinicianId",id,"patientId","patient-a"));
        for(int i=0;i<2;i++)mvc.perform(post("/api/v1/admin/assignments").header("Authorization",admin).contentType("application/json").content(input)).andExpect(status().isOk());
        assertEquals(1,care.db().queryForObject("SELECT COUNT(*) FROM care_assignments WHERE clinician_id=?",Integer.class,id));
        mvc.perform(get(route).header("Authorization",session)).andExpect(status().isOk());
        mvc.perform(delete("/api/v1/admin/assignments/"+id+"/patient-a").header("Authorization",admin)).andExpect(status().isOk());
        mvc.perform(get(route).header("Authorization",session)).andExpect(status().isForbidden());
    }
    @Test void lockingRevokesSessionsAndUnlockingDoesNotRestoreThem()throws Exception{
        mvc.perform(patch("/api/v1/admin/users/patient-a/status").header("Authorization",admin).contentType("application/json").content("{\"enabled\":false,\"reason\":\"Kiểm thử khóa\"}")).andExpect(status().isOk()).andExpect(jsonPath("$.enabled").value(false));
        mvc.perform(get("/api/v1/auth/me").header("Authorization",patient)).andExpect(status().isUnauthorized());
        mvc.perform(post("/api/v1/auth/login").contentType("application/json").content("{\"email\":\"patient.a@glucocare.vn\",\"password\":\"Demo@123456\"}")).andExpect(status().isUnauthorized());
        mvc.perform(patch("/api/v1/admin/users/patient-a/status").header("Authorization",admin).contentType("application/json").content("{\"enabled\":true,\"reason\":\"Mở lại\"}")).andExpect(status().isOk());
        mvc.perform(get("/api/v1/auth/me").header("Authorization",patient)).andExpect(status().isUnauthorized());assertNotNull(token("patient.a@glucocare.vn"));
        assertTrue(care.db().queryForObject("SELECT details FROM audit_logs WHERE action='DISABLE_ACCOUNT' AND patient_id='patient-a'",String.class).contains("Kiểm thử khóa"));
    }
    @Test void missingStatusAndSelfLockAreRejected()throws Exception{
        String id=care.db().queryForObject("SELECT id FROM users WHERE email='admin@glucocare.vn'",String.class);
        mvc.perform(patch("/api/v1/admin/users/"+id+"/status").header("Authorization",admin).contentType("application/json").content("{\"enabled\":false,\"reason\":\"self\"}")).andExpect(status().isConflict());
        mvc.perform(patch("/api/v1/admin/users/patient-a/status").header("Authorization",admin).contentType("application/json").content("{\"reason\":\"missing enabled\"}")).andExpect(status().isBadRequest());
        mvc.perform(post("/api/v1/admin/assignments").header("Authorization",admin).contentType("application/json").content("{\"clinicianId\":\"patient-a\",\"patientId\":\"patient-b\"}")).andExpect(status().isBadRequest());
    }
    @Test void readingsFilterPaginationAndSummaryUseWholeFilteredDataset()throws Exception{
        Instant start=Instant.parse("2026-01-01T00:00:00Z");
        for(int i=0;i<3;i++){
            var input=Map.of("value",new double[]{65,110,190}[i],"unit","mg/dL","measuredAt",start.plusSeconds(i*60).toString(),"context","POST_MEAL","source","MANUAL","quality",i==2?"SUSPECT":"VALID","symptoms","","needsAssistance",false,"idempotencyKey",UUID.randomUUID().toString());
            mvc.perform(post("/api/v1/patients/patient-a/readings").header("Authorization",patient).contentType("application/json").content(json.writeValueAsString(input))).andExpect(status().isOk());
        }
        String filter="?from=2026-01-01T00:00:00Z&to=2026-01-02T00:00:00Z&source=MANUAL&context=POST_MEAL";
        mvc.perform(get("/api/v1/patients/patient-a/readings/page"+filter+"&size=2").header("Authorization",patient)).andExpect(status().isOk()).andExpect(jsonPath("$.total").value(3)).andExpect(jsonPath("$.items.length()").value(2)).andExpect(jsonPath("$.items[0].value_mgdl").value(190));
        mvc.perform(get("/api/v1/patients/patient-a/readings/page"+filter+"&size=2&page=1").header("Authorization",patient)).andExpect(status().isOk()).andExpect(jsonPath("$.items.length()").value(1)).andExpect(jsonPath("$.items[0].value_mgdl").value(65));
        mvc.perform(get("/api/v1/patients/patient-a/readings/summary"+filter).header("Authorization",patient)).andExpect(status().isOk()).andExpect(jsonPath("$.total").value(3)).andExpect(jsonPath("$.valid_count").value(2)).andExpect(jsonPath("$.average_mgdl").value(87.5)).andExpect(jsonPath("$.low_count").value(1)).andExpect(jsonPath("$.in_target_percent").value(50.0));
        var csv=mvc.perform(get("/api/v1/patients/patient-a/readings/export"+filter).header("Authorization",patient))
            .andExpect(status().isOk()).andExpect(content().contentTypeCompatibleWith("text/csv"))
            .andExpect(header().string("Cache-Control","no-store"))
            .andExpect(header().string("Content-Disposition","attachment; filename=\"glucose-filtered.csv\""))
            .andReturn().getResponse().getContentAsString(java.nio.charset.StandardCharsets.UTF_8);
        var lines=csv.split("\r\n");assertEquals(4,lines.length);assertTrue(lines[0].startsWith("\uFEFFThời gian"));
        assertTrue(lines[1].contains("\"190.0\",\"Sau ăn\",\"MANUAL\",\"SUSPECT\""));
        assertTrue(lines[3].contains("\"65.0\""));
        assertEquals(1,care.db().queryForObject("SELECT COUNT(*) FROM audit_logs WHERE action='EXPORT_READINGS_CSV' AND patient_id='patient-a'",Integer.class));
        String empty=mvc.perform(get("/api/v1/patients/patient-a/readings/export?from=2000-01-01T00:00:00Z&to=2000-01-02T00:00:00Z").header("Authorization",patient)).andExpect(status().isOk()).andReturn().getResponse().getContentAsString(java.nio.charset.StandardCharsets.UTF_8);
        assertEquals(1,empty.split("\r\n").length);
    }
    @Test void csvExportRejectsOversizedResultInsteadOfTruncating()throws Exception{
        var rows=new ArrayList<Object[]>();
        for(int i=0;i<ReadingController.EXPORT_LIMIT;i++)rows.add(new Object[]{UUID.randomUUID().toString(),UUID.randomUUID().toString()});
        care.db().batchUpdate("INSERT INTO glucose_readings (id,patient_id,value_mgdl,original_value,original_unit,measured_at,context,source,quality,symptoms,needs_assistance,idempotency_key,created_at) VALUES (?,'patient-a',100,100,'mg/dL','2000-01-01T00:00:00Z','FASTING','MANUAL','VALID','',false,?,'2000-01-01T00:00:00Z')",rows);
        String route="/api/v1/patients/patient-a/readings/export?from=2000-01-01T00:00:00Z&to=2000-01-02T00:00:00Z";
        String csv=mvc.perform(get(route).header("Authorization",patient)).andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        assertEquals(ReadingController.EXPORT_LIMIT+1,csv.split("\r\n").length);
        care.db().update("INSERT INTO glucose_readings (id,patient_id,value_mgdl,original_value,original_unit,measured_at,context,source,quality,symptoms,needs_assistance,idempotency_key,created_at) VALUES (?,'patient-a',100,100,'mg/dL','2000-01-01T00:00:00Z','FASTING','MANUAL','VALID','',false,?,'2000-01-01T00:00:00Z')",UUID.randomUUID().toString(),UUID.randomUUID().toString());
        mvc.perform(get(route).header("Authorization",patient)).andExpect(status().isUnprocessableEntity()).andExpect(jsonPath("$.message").exists());
    }
    @Test void escalationAuditIdentifiesAlertAndRetriesKeepOriginalTimestamp()throws Exception{
        var input=Map.of("value",65,"unit","mg/dL","measuredAt",Instant.now().toString(),"context","PRE_MEAL","source","MANUAL","quality","VALID","symptoms","","needsAssistance",false,"idempotencyKey",UUID.randomUUID().toString());
        var saved=mvc.perform(post("/api/v1/patients/patient-a/readings").header("Authorization",patient).contentType("application/json").content(json.writeValueAsString(input))).andExpect(status().isOk()).andReturn();
        String reading=json.readTree(saved.getResponse().getContentAsString()).get("id").asText();
        String alert=care.db().queryForObject("SELECT id FROM alerts WHERE reading_id=?",String.class,reading);
        String route="/api/v1/patients/patient-a/alerts/"+alert+"/escalate";
        mvc.perform(post(route).header("Authorization",patient)).andExpect(status().isOk());
        Object at=care.db().queryForMap("SELECT escalated_at FROM alerts WHERE id=?",alert).get("escalated_at");
        mvc.perform(post(route).header("Authorization",patient)).andExpect(status().isOk());
        assertEquals(at,care.db().queryForMap("SELECT escalated_at FROM alerts WHERE id=?",alert).get("escalated_at"));
        var logs=care.db().queryForList("SELECT details FROM audit_logs WHERE action='ESCALATION_REQUEST_RECORDED' AND patient_id='patient-a'");
        assertEquals(1,logs.size());assertTrue(logs.get(0).get("details").toString().contains(alert));assertTrue(logs.get(0).get("details").toString().contains("RECORDED_NOT_SENT"));
    }
    @Test void historyQueriesRejectInvalidFiltersAndCrossPatientAccess()throws Exception{
        for(String suffix:new String[]{"/page","/summary","/export"}){
            mvc.perform(get("/api/v1/patients/patient-b/readings"+suffix).header("Authorization",patient)).andExpect(status().isForbidden());
            mvc.perform(get("/api/v1/patients/patient-a/readings"+suffix+"?from=bad-date").header("Authorization",patient)).andExpect(status().isBadRequest());
            mvc.perform(get("/api/v1/patients/patient-a/readings"+suffix+"?from=2026-10-31T00:00:00Z&to=2026-01-01T00:00:00Z").header("Authorization",patient)).andExpect(status().isBadRequest());
        }
        mvc.perform(get("/api/v1/patients/patient-a/readings/page?size=101").header("Authorization",patient)).andExpect(status().isBadRequest());
        mvc.perform(get("/api/v1/patients/patient-a/readings/summary?source=FAKE").header("Authorization",patient)).andExpect(status().isBadRequest());
    }
}
