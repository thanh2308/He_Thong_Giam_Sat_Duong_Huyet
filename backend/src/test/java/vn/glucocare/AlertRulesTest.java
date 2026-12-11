package vn.glucocare;

import static org.junit.jupiter.api.Assertions.*;
import java.time.Instant;
import org.junit.jupiter.api.Test;

class AlertRulesTest {
    AlertRules.Result rule(double value,String context,String quality,boolean assistance,boolean symptoms) {return AlertRules.evaluate(value,context,quality,assistance,symptoms,Instant.now(),80,130,180);}
    @Test void mandatoryScenarios() {
        assertNull(rule(110,"FASTING","VALID",false,false));
        assertEquals("LOW_LEVEL_1",rule(65,"FASTING","VALID",false,false).code());
        assertEquals("LOW_LEVEL_2",rule(48,"FASTING","VALID",false,false).code());
        assertEquals("WARNING",rule(190,"POST_MEAL","VALID",false,false).severity());
    }
    @Test void exactSafetyBoundaries() {
        assertEquals("LOW_LEVEL_2",rule(53,"RANDOM","VALID",false,false).code());
        assertEquals("LOW_LEVEL_1",rule(54,"RANDOM","VALID",false,false).code());
        assertEquals("LOW_LEVEL_1",rule(69,"RANDOM","VALID",false,false).code());
        assertEquals("BELOW_TARGET",rule(70,"RANDOM","VALID",false,false).code());
        assertNull(rule(180,"POST_MEAL","VALID",false,false));
    }
    @Test void personalHighThresholdDependsOnContextAndIsNotAutomaticallyAnEmergency() {
        assertNull(rule(130,"PRE_MEAL","VALID",false,false));
        assertEquals("ABOVE_TARGET",rule(131,"PRE_MEAL","VALID",false,false).code());
        assertNull(rule(131,"POST_MEAL","VALID",false,false));
        assertEquals("WARNING",rule(181,"POST_MEAL","VALID",false,false).severity());
        assertEquals("ABOVE_TARGET",rule(131,"BEDTIME","VALID",false,false).code());
    }
    @Test void invalidSensorRequiresVerification() {assertEquals("VERIFY_READING",rule(48,"RANDOM","SUSPECT",false,false).code());}
    @Test void assistanceDoesNotDependOnNumber() {assertEquals("ASSISTANCE_REQUIRED",rule(112,"RANDOM","VALID",true,false).code());}
    @Test void highGlucoseWithSymptoms() {assertEquals("HIGH_WITH_SYMPTOMS",rule(310,"RANDOM","VALID",false,true).code());}
    @Test void historicalLowNeedsCurrentCheck() {assertTrue(AlertRules.evaluate(48,"RANDOM","VALID",false,false,Instant.now().minusSeconds(7200),80,130,180).message().contains("quá khứ"));}
}
