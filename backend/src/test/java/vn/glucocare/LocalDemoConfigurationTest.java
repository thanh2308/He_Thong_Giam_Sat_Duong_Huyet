package vn.glucocare;

import org.junit.jupiter.api.Test;
import org.springframework.boot.env.YamlPropertySourceLoader;
import org.springframework.core.io.ClassPathResource;
import org.springframework.mock.env.MockEnvironment;
import static org.junit.jupiter.api.Assertions.*;

class LocalDemoConfigurationTest {
    @Test void localDemoDefaultsOnButCanBeDisabledByEnvironment() throws Exception {
        var env=new MockEnvironment();
        env.getPropertySources().addLast(java.util.Objects.requireNonNull(new YamlPropertySourceLoader()
            .load("local",new ClassPathResource("application-local.yml")).get(0)));
        assertEquals(Boolean.TRUE,env.getProperty("app.demo-enabled",Boolean.class));
        env.withProperty("DEMO_ENABLED","false");
        assertEquals(Boolean.FALSE,env.getProperty("app.demo-enabled",Boolean.class));
        env.withProperty("DEMO_ENABLED","true");
        assertEquals(Boolean.TRUE,env.getProperty("app.demo-enabled",Boolean.class));
    }
}
