package vn.glucocare;

import java.time.*;
import java.util.*;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;
import static org.mockito.Mockito.*;
import static org.mockito.ArgumentMatchers.*;
import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest(properties={"spring.datasource.url=${TEST_DATABASE_URL:jdbc:h2:mem:test;MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE;DB_CLOSE_DELAY=-1}","spring.datasource.username=${TEST_DATABASE_USER:sa}","spring.datasource.password=${TEST_DATABASE_PASSWORD:}","app.demo-enabled=true","app.demo-password=Demo@123456","app.push-enabled=false"})
@AutoConfigureMockMvc @Transactional
class NotificationDeliveryTest {
    @Autowired MockMvc mvc; @Autowired ObjectMapper json; @Autowired CareService care; @Autowired NotificationService notifications;
    @MockitoBean PushGateway gateway;
    String bearer;
    @BeforeEach void register()throws Exception{
        var response=mvc.perform(post("/api/v1/auth/login").contentType("application/json").content("{\"email\":\"patient.a@glucocare.vn\",\"password\":\"Demo@123456\"}")).andExpect(status().isOk()).andReturn();
        bearer="Bearer "+json.readTree(response.getResponse().getContentAsString()).get("token").asText();
        mvc.perform(post("/api/v1/notification-devices").header("Authorization",bearer).contentType("application/json").content("{\"token\":\"ExpoPushToken[acceptance-fixture]\"}")).andExpect(status().isOk()).andExpect(jsonPath("$.token").doesNotExist());
    }
    void alert(Instant at,String quality){care.reading(new Security.Actor("patient-a","Fixture","PATIENT"),"patient-a",new ApiController.Reading(65,"mg/dL",at,"PRE_MEAL","MANUAL",quality,"",false,CareService.id()),false);}
    String state(){return care.db().queryForObject("SELECT state FROM notification_deliveries",String.class);}
    @Test void providerReceiptIsSeparateFromClinicalState(){
        alert(Instant.now(),"VALID");when(gateway.send(anyString())).thenReturn(Map.of("status","ok","id","ticket-fixture"));
        notifications.processDue();assertEquals("ACCEPTED",state());
        care.db().update("UPDATE notification_deliveries SET next_at=?",CareService.now().minusSeconds(1));
        when(gateway.receipt("ticket-fixture")).thenReturn(Map.of("status","ok"));notifications.processDue();
        assertEquals("PROVIDER_ACCEPTED",state());
        assertEquals("PENDING",care.db().queryForObject("SELECT status FROM alerts WHERE id=(SELECT alert_id FROM notification_deliveries)",String.class));
    }
    @Test void unknownSendIsNotBlindlyRetried(){
        alert(Instant.now(),"VALID");when(gateway.send(anyString())).thenThrow(new IllegalStateException("timeout"));
        notifications.processDue();notifications.processDue();assertEquals("UNKNOWN",state());verify(gateway,times(1)).send(anyString());
    }
    @Test void oldAndSuspectReadingsDoNotQueueLivePush(){
        alert(Instant.now().minusSeconds(3600),"VALID");alert(Instant.now(),"SUSPECT");
        assertEquals(0,care.db().queryForObject("SELECT COUNT(*) FROM notification_deliveries",Integer.class));
    }
    @Test void logoutCancelsPendingDelivery()throws Exception{
        alert(Instant.now(),"VALID");mvc.perform(post("/api/v1/auth/logout").header("Authorization",bearer)).andExpect(status().isOk());
        notifications.processDue();assertEquals("CANCELLED",state());verifyNoInteractions(gateway);
    }
    @Test void invalidTokenAndAnonymousRegistrationAreRejected()throws Exception{
        mvc.perform(post("/api/v1/notification-devices").contentType("application/json").content("{\"token\":\"ExpoPushToken[x]\"}")).andExpect(status().isUnauthorized());
        mvc.perform(post("/api/v1/notification-devices").header("Authorization",bearer).contentType("application/json").content("{\"token\":\"https://attacker.invalid\"}")).andExpect(status().isBadRequest());
        mvc.perform(get("/api/v1/notification-devices/deliveries").header("Authorization",bearer)).andExpect(status().isOk()).andExpect(content().json("[]"));
    }
    @Test void deviceNotRegisteredStopsFurtherDelivery(){
        alert(Instant.now(),"VALID");when(gateway.send(anyString())).thenReturn(Map.of("status","error","details",Map.of("error","DeviceNotRegistered")));
        notifications.processDue();assertEquals("FAILED",state());
        assertEquals(false,care.db().queryForObject("SELECT enabled FROM notification_devices",Boolean.class));
    }
    @Test void transientProviderErrorsHaveBackoffAndStopAfterFiveAttempts(){
        alert(Instant.now(),"VALID");
        when(gateway.send(anyString())).thenThrow(new org.springframework.web.client.HttpServerErrorException(org.springframework.http.HttpStatus.SERVICE_UNAVAILABLE));
        notifications.processDue();assertEquals("PENDING",state());notifications.processDue();verify(gateway,times(1)).send(anyString());
        for(int i=1;i<5;i++){care.db().update("UPDATE notification_deliveries SET next_at=?",CareService.now().minusSeconds(1));notifications.processDue();}
        assertEquals("FAILED",state());notifications.processDue();verify(gateway,times(5)).send(anyString());
    }
    @Test void receiptRateLimitDoesNotSendTheMessageAgain(){
        alert(Instant.now(),"VALID");when(gateway.send(anyString())).thenReturn(Map.of("status","ok","id","ticket-rate"));notifications.processDue();
        when(gateway.receipt("ticket-rate")).thenReturn(Map.of("status","error","details",Map.of("error","MessageRateExceeded")));
        care.db().update("UPDATE notification_deliveries SET next_at=?",CareService.now().minusSeconds(1));notifications.processDue();
        assertEquals("ACCEPTED",state());verify(gateway,times(1)).send(anyString());
    }
    @Test void interruptedSendBecomesUnknownInsteadOfDuplicating(){
        alert(Instant.now(),"VALID");care.db().update("UPDATE notification_deliveries SET state='SENDING',updated_at=?",CareService.now().minusMinutes(3));
        notifications.processDue();assertEquals("UNKNOWN",state());verifyNoInteractions(gateway);
    }
}
