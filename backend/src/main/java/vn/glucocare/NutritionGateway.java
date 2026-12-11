package vn.glucocare;

import java.time.Duration;
import java.util.*;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.server.ResponseStatusException;

@Component
class NutritionGateway {
    private final RestClient client;
    private final FoodCatalog catalog;
    NutritionGateway(@Value("${app.nutrition-url}") String url,FoodCatalog catalog) {
        this.catalog=catalog;
        var factory=new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(3000); factory.setReadTimeout(10000);
        client=RestClient.builder().baseUrl(url).requestFactory(factory).build();
    }
    @SuppressWarnings("unchecked") Map<String,Object> call(String path, Object input) {
        try {
            if(input instanceof Map<?,?> map && !map.containsKey("catalog")){
                var request=new LinkedHashMap<Object,Object>(map);request.put("catalog",foods());input=request;
            }
            return Objects.requireNonNull(client.post().uri(path).body(input).retrieve().body(Map.class));
        }
        catch (RestClientException e) { throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,"Bộ máy dinh dưỡng chưa sẵn sàng hoặc dữ liệu không hợp lệ. Không tạo khẩu phần thay thế."); }
    }
    @SuppressWarnings("unchecked") List<Map<String,Object>> foods() {
        try { return catalog.overlay(Objects.requireNonNull(client.get().uri("/foods").retrieve().body(List.class))); }
        catch (RestClientException e) { throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,"Không tải được dữ liệu thực phẩm"); }
    }
}
