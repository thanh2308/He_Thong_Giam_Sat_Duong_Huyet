package vn.glucocare;

import java.time.*;
import java.util.*;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import static org.mockito.ArgumentMatchers.*;

@SpringBootTest(properties={"spring.datasource.url=${TEST_DATABASE_URL:jdbc:h2:mem:test;MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE;DB_CLOSE_DELAY=-1}","spring.datasource.username=${TEST_DATABASE_USER:sa}","spring.datasource.password=${TEST_DATABASE_PASSWORD:}","app.demo-enabled=true","app.demo-password=Demo@123456"})
@AutoConfigureMockMvc
@Transactional
class FinalAcceptanceTest {
    @Autowired CareService care;
    @MockitoBean NutritionGateway nutrition;
    final Security.Actor actor=new Security.Actor("patient-a","Fixture","PATIENT");
    Map<String,Object> reading(Instant at,String context){
        return care.reading(actor,"patient-a",new ApiController.Reading(110,"mg/dL",at,context,"MANUAL","VALID","",false,CareService.id()),false);
    }
    String meal(Instant at){
        String plan=CareService.id();
        care.db().update("INSERT INTO meal_plans VALUES (?,?,?,?,?)",plan,"patient-a",care.target("patient-a").get("id"),"{}",CareService.now());
        when(nutrition.call(eq("/calculate"),any())).thenAnswer(invocation->new LinkedHashMap<>(Map.of("carbs",30.0,"kcal",300.0,"items",List.of(Map.of("food_id","rice","grams",150)))));
        return care.logMeal(actor,"patient-a",new ApiController.Meal(plan,at,List.of(new ApiController.Item("rice",150)),"Acceptance fixture")).get("id").toString();
    }
    @Test void overlappingMealsChooseLatestEligibleMealInBothInputOrders(){
        Instant start=Instant.now().minus(Duration.ofDays(5));
        String old=meal(start),latest=meal(start.plusSeconds(1800));
        String first=reading(start.plusSeconds(5400),"POST_MEAL").get("id").toString();
        assertEquals(latest,care.db().queryForObject("SELECT meal_id FROM meal_glucose_links WHERE reading_id=?",String.class,first));
        Instant other=start.minus(Duration.ofDays(2));
        String second=reading(other.plusSeconds(5400),"POST_MEAL").get("id").toString();
        String newLatest=meal(other.plusSeconds(1800));
        meal(other);
        assertEquals(newLatest,care.db().queryForObject("SELECT meal_id FROM meal_glucose_links WHERE reading_id=?",String.class,second));
        assertEquals(0,care.db().queryForObject("SELECT COUNT(*) FROM meal_glucose_links WHERE meal_id=?",Integer.class,old));
    }
    @Test void bedtimeAndTimezoneArePreserved(){
        Instant at=OffsetDateTime.parse("2026-11-01T23:10:00+07:00").toInstant();
        var saved=reading(at,"BEDTIME");
        assertEquals("BEDTIME",saved.get("context"));
        assertEquals(at,((OffsetDateTime)saved.get("measured_at")).toInstant());
    }
    @Test void overlapNeverCreatesMultipleLinksForOneReading(){
        Instant at=Instant.now().minus(Duration.ofDays(8));
        String rid=reading(at.plusSeconds(7200),"POST_MEAL").get("id").toString();
        meal(at);meal(at.plusSeconds(600));meal(at.plusSeconds(1200));
        assertEquals(1,care.db().queryForObject("SELECT COUNT(*) FROM meal_glucose_links WHERE reading_id=?",Integer.class,rid));
    }
    @Test void unsupportedConditionsRejectRecommendationBeforeCallingEngine(){
        care.db().update("UPDATE patient_profiles SET conditions='UNSUPPORTED_FIXTURE' WHERE id='patient-a'");
        var error=assertThrows(org.springframework.web.server.ResponseStatusException.class,()->care.recommendations(actor,"patient-a"));
        assertEquals(422,error.getStatusCode().value());verifyNoInteractions(nutrition);
    }
    @Test void recommendationUsesNewestApprovedTarget(){
        int version=((Number)care.target("patient-a").get("version")).intValue()+1;
        String clinician=care.db().queryForObject("SELECT id FROM users WHERE email='doctor@glucocare.vn'",String.class);
        care.db().update("INSERT INTO glucose_targets VALUES (?,?,?,?,?,?,?,?,?,?,?,?)",CareService.id(),"patient-a",version,80,130,180,30,45,400,600,clinician,CareService.now());
        when(nutrition.call(eq("/recommend"),any())).thenReturn(Map.of("plans",List.of(),"message","fixture"));
        care.recommendations(actor,"patient-a");
        verify(nutrition).call(eq("/recommend"),argThat(input->input instanceof Map<?,?> m && ((Number)m.get("carb_min")).doubleValue()==30 && ((Number)m.get("carb_max")).doubleValue()==45));
    }
}
