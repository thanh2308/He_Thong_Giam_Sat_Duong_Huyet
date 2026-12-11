package vn.glucocare;

import org.springframework.boot.actuate.health.*;
import org.springframework.stereotype.Component;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.web.client.RestClient;
import org.springframework.http.client.SimpleClientHttpRequestFactory;

/** Health endpoint exposes only UP/DOWN unless an authorized operator requests details. */
@Component("nutrition")
class ServiceHealth implements HealthIndicator {
    private final RestClient client;
    ServiceHealth(@Value("${app.nutrition-url}") String url){
        var factory=new SimpleClientHttpRequestFactory();factory.setConnectTimeout(1000);factory.setReadTimeout(1000);
        client=RestClient.builder().baseUrl(url).requestFactory(factory).build();
    }
    public Health health(){
        try{client.get().uri("/health").retrieve().toBodilessEntity();return Health.up().build();}
        catch(Exception e){return Health.down().build();}
    }
}
