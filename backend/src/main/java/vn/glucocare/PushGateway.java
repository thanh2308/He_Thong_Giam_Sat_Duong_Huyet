package vn.glucocare;

import java.util.*;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.http.client.SimpleClientHttpRequestFactory;

@Component
class PushGateway {
    private final RestClient client;
    PushGateway(@Value("${app.push-url:https://exp.host/--/api/v2/push}") String url,@Value("${app.push-access-token:}") String accessToken){
        var factory=new SimpleClientHttpRequestFactory();factory.setConnectTimeout(3000);factory.setReadTimeout(5000);
        var builder=RestClient.builder().baseUrl(url).requestFactory(factory);
        if(!accessToken.isBlank())builder.defaultHeader("Authorization","Bearer "+accessToken);
        client=builder.build();
    }
    @SuppressWarnings("unchecked") Map<String,Object> send(String token){
        var response=Objects.requireNonNull(client.post().uri("/send").body(Map.of("to",token,"title","GlucoCare","body","Bạn có cập nhật cần xem trong ứng dụng.","sound","default")).retrieve().body(Map.class));
        if(!(response.get("data") instanceof Map<?,?> data))throw new IllegalStateException("Invalid provider response");
        return (Map<String,Object>)data;
    }
    @SuppressWarnings("unchecked") Map<String,Object> receipt(String ticket){
        var response=Objects.requireNonNull(client.post().uri("/getReceipts").body(Map.of("ids",List.of(ticket))).retrieve().body(Map.class));
        if(!(response.get("data") instanceof Map<?,?> data))throw new IllegalStateException("Invalid receipt response");
        Object item=data.get(ticket);
        return item instanceof Map<?,?>?(Map<String,Object>)item:Map.of();
    }
}
