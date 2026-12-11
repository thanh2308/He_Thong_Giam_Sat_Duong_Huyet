package vn.glucocare;

import java.time.*;
import java.util.*;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.web.client.RestClientResponseException;

/** Provider acceptance is not device delivery. Alert state is never changed here. */
@Service
class NotificationService {
    private final JdbcTemplate db;
    private final PushGateway gateway;
    private final TransactionTemplate tx;
    private final boolean enabled;
    NotificationService(JdbcTemplate db,PushGateway gateway,PlatformTransactionManager manager,@Value("${app.push-enabled:false}") boolean enabled){this.db=db;this.gateway=gateway;this.tx=new TransactionTemplate(manager);this.enabled=enabled;}
    void enqueue(String alert,String patient){
        for(var device:db.queryForList("SELECT id FROM notification_devices WHERE user_id=? AND enabled=TRUE",patient))
            db.update("INSERT INTO notification_deliveries (id,alert_id,device_id,state,next_at,updated_at) VALUES (?,?,?,'PENDING',?,?)",CareService.id(),alert,device.get("id"),CareService.now(),CareService.now());
    }
    @Scheduled(fixedDelayString="${app.push-poll-ms:30000}")
    void tick(){if(enabled)processDue();}
    synchronized void processDue(){
        // A crashed in-flight send may have reached the provider; do not blindly resend it.
        db.update("UPDATE notification_deliveries SET state='UNKNOWN',provider_code='INTERRUPTED_SEND',updated_at=? WHERE state='SENDING' AND updated_at<?",CareService.now(),CareService.now().minusMinutes(2));
        for(var row:db.queryForList("SELECT id FROM notification_deliveries WHERE state IN ('PENDING','ACCEPTED') AND next_at<=? ORDER BY next_at LIMIT 20",CareService.now())){
            String id=row.get("id").toString();
            var claimed=tx.execute(status->{
                var rows=db.queryForList("SELECT n.*,d.push_token,d.session_hash,d.enabled,u.enabled AS user_enabled,a.status AS alert_status FROM notification_deliveries n JOIN notification_devices d ON d.id=n.device_id JOIN users u ON u.id=d.user_id JOIN alerts a ON a.id=n.alert_id WHERE n.id=? FOR UPDATE",id);
                if(rows.isEmpty())return null;
                var r=rows.get(0);String state=r.get("state").toString();
                if(!Set.of("PENDING","ACCEPTED").contains(state))return null;
                boolean sessionActive=db.queryForObject("SELECT COUNT(*) FROM sessions WHERE token_hash=? AND expires_at>?",Integer.class,r.get("session_hash"),CareService.now())>0;
                if(!sessionActive||!Boolean.TRUE.equals(r.get("enabled"))||!Boolean.TRUE.equals(r.get("user_enabled"))||r.get("alert_status").equals("RESOLVED")){update(id,"CANCELLED",null,null,0);return null;}
                db.update("UPDATE notification_deliveries SET state='SENDING',updated_at=? WHERE id=?",CareService.now(),id);
                return r;
            });
            if(claimed==null)continue;
            int attempts=((Number)claimed.get("attempts")).intValue()+1;
            try{
                boolean receipt=claimed.get("state").equals("ACCEPTED");
                var result=receipt?gateway.receipt(claimed.get("ticket_id").toString()):gateway.send(claimed.get("push_token").toString());
                if(receipt&&result.isEmpty()){
                    update(id,attempts>=12?"UNKNOWN":"ACCEPTED",null,"RECEIPT_PENDING",attempts);continue;
                }
                if("ok".equals(result.get("status"))){
                    if(!receipt&&!(result.get("id") instanceof String))throw new IllegalStateException("Missing ticket");
                    update(id,receipt?"PROVIDER_ACCEPTED":"ACCEPTED",receipt?null:result.get("id").toString(),null,receipt?attempts:0);
                }else{
                    String code=result.get("details") instanceof Map<?,?> details?String.valueOf(details.get("error")):"PROVIDER_ERROR";
                    if(code.equals("DeviceNotRegistered"))db.update("UPDATE notification_devices SET enabled=FALSE WHERE id=?",claimed.get("device_id"));
                    update(id,code.equals("MessageRateExceeded")&&attempts<5?(receipt?"ACCEPTED":"PENDING"):"FAILED",null,code,attempts);
                }
            }catch(RestClientResponseException e){
                boolean retry=e.getStatusCode().value()==429||e.getStatusCode().is5xxServerError();
                boolean receipt=claimed.get("state").equals("ACCEPTED");
                update(id,retry&&attempts<5?(receipt?"ACCEPTED":"PENDING"):"FAILED",null,"HTTP_"+e.getStatusCode().value(),attempts);
            }catch(Exception e){update(id,"UNKNOWN",null,"UNCONFIRMED_PROVIDER_RESPONSE",attempts);}
        }
    }
    void update(String id,String state,@org.springframework.lang.Nullable String ticket,@org.springframework.lang.Nullable String code,int attempts){
        long wait=state.equals("ACCEPTED")?900:Math.min(900,30L*(1L<<Math.min(attempts,5)));
        db.update("UPDATE notification_deliveries SET state=?,ticket_id=COALESCE(?,ticket_id),provider_code=?,attempts=?,next_at=?,updated_at=? WHERE id=?",state,ticket,code,attempts,CareService.now().plusSeconds(wait),CareService.now(),id);
    }
}
