package com.learningenglish.telegram;

import java.net.URI;
import java.net.http.*;
import java.time.Duration;
import java.util.Map;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.stereotype.Component;

@Component
public class TelegramHttpGateway implements TelegramGateway {
    private static final java.util.Set<String> METHODS=java.util.Set.of("sendMessage","sendAudio",TelegramOutgoing.EDIT_BUTTONS);
    private final TelegramProperties properties;
    private final ObjectMapper mapper;
    private final HttpClient client;
    @org.springframework.beans.factory.annotation.Autowired
    public TelegramHttpGateway(TelegramProperties properties,ObjectMapper mapper) {
        this(properties,mapper,HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).followRedirects(HttpClient.Redirect.NEVER).build());
    }
    TelegramHttpGateway(TelegramProperties properties,ObjectMapper mapper,HttpClient client) { this.properties=properties; this.mapper=mapper; this.client=client; }
    @Override public long send(String method,long chatId,String content) {
        if(!properties.enabled()) { throw new SendFailure("DISABLED",null,false); }
        if(!METHODS.contains(method)) { throw new SendFailure("INVALID_METHOD",null,false); }
        try {
            Map<String,Object> fields=new java.util.LinkedHashMap<>(method.equals("sendAudio")?Map.of("audio",content):TelegramMessage.body(content));
            fields.put("chat_id",chatId);
            var body=mapper.writeValueAsString(fields);
            var request=HttpRequest.newBuilder(URI.create("https://api.telegram.org/bot"+properties.botToken()+"/"+method))
                    .timeout(Duration.ofSeconds(10)).header("Content-Type","application/json").POST(HttpRequest.BodyPublishers.ofString(body)).build();
            var response=client.send(request,HttpResponse.BodyHandlers.ofString());
            var json=mapper.readTree(response.body());
            int error=json.path("error_code").asInt(response.statusCode());
            if(response.statusCode()/100==2 && json.path("ok").asBoolean() && json.path("result").path("message_id").canConvertToLong()) {
                return json.path("result").path("message_id").asLong();
            }
            if(error==429) { throw new SendFailure("RATE_LIMITED",Math.max(1,Math.min(86400,json.path("parameters").path("retry_after").asInt(60))),false); }
            throw new SendFailure(error==403?"BOT_BLOCKED":error==401?"BOT_CREDENTIALS_INVALID":"PROVIDER_REJECTED",null,response.statusCode()>=500);
        } catch(SendFailure known) { throw known; }
        // No connection means nothing was sent, so a later retry cannot duplicate the message.
        catch(java.net.ConnectException | HttpConnectTimeoutException offline) { throw new SendFailure("PROVIDER_UNREACHABLE",60,false); }
        catch(InterruptedException interrupted) { Thread.currentThread().interrupt(); throw new SendFailure("TRANSPORT_UNKNOWN",null,true); }
        catch(Exception invalid) { throw new SendFailure("TRANSPORT_UNKNOWN",null,true); }
    }
}
