package vn.glucocare;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

@SpringBootApplication(exclude=org.springframework.boot.autoconfigure.security.servlet.UserDetailsServiceAutoConfiguration.class)
@org.springframework.scheduling.annotation.EnableScheduling
@io.swagger.v3.oas.annotations.security.SecurityScheme(name="bearerAuth",type=io.swagger.v3.oas.annotations.enums.SecuritySchemeType.HTTP,scheme="bearer")
@io.swagger.v3.oas.annotations.OpenAPIDefinition(security=@io.swagger.v3.oas.annotations.security.SecurityRequirement(name="bearerAuth"))
public class Application {
    public static void main(String[] args) { SpringApplication.run(Application.class, args); }
}
