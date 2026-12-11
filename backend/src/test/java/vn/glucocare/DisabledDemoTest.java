package vn.glucocare;

import java.time.*;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest(properties={"spring.datasource.url=${TEST_DATABASE_URL:jdbc:h2:mem:disabled;MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE;DB_CLOSE_DELAY=-1}","spring.datasource.username=${TEST_DATABASE_USER:sa}","spring.datasource.password=${TEST_DATABASE_PASSWORD:}","app.demo-enabled=false","app.demo-password="})
@AutoConfigureMockMvc
@Transactional
class DisabledDemoTest {
    @Autowired MockMvc mvc;@Autowired JdbcTemplate db;
    @Test void authenticatedUsersCannotUseSimulatorWhenDemoIsDisabled()throws Exception{
        String id=UUID.randomUUID().toString(),rawToken=UUID.randomUUID().toString();
        db.update("INSERT INTO users (id,email,password_hash,name,role) VALUES (?,?,?,?,?)",id,id+"@example.test","unused-password-hash","Non-demo fixture","PATIENT");
        db.update("INSERT INTO sessions VALUES (?,?,?)",Security.hash(rawToken),id,OffsetDateTime.now(ZoneOffset.UTC).plusHours(1));
        String token="Bearer "+rawToken;
        mvc.perform(get("/api/v1/auth/me").header("Authorization",token)).andExpect(status().isOk()).andExpect(jsonPath("$.demo").value(false));
        mvc.perform(post("/api/v1/patients/"+id+"/demo/step").header("Authorization",token).contentType("application/json").content("{\"step\":0,\"runId\":\"disabled-test\",\"startedAt\":\"2026-01-01T00:00:00Z\",\"scenario\":\"normal\"}")).andExpect(status().isNotFound());
        mvc.perform(delete("/api/v1/patients/"+id+"/demo").header("Authorization",token)).andExpect(status().isNotFound());
    }
}
