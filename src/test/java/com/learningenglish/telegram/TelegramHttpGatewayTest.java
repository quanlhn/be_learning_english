package com.learningenglish.telegram;

import java.net.http.*;
import java.time.Duration;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

class TelegramHttpGatewayTest {
    final HttpClient client=mock(HttpClient.class);
    final TelegramProperties properties=new TelegramProperties(true,"123:abcdefghijklmnopqrstuvwxyz","learn_test_bot","a".repeat(32),Duration.ofMinutes(10));
    final TelegramHttpGateway gateway=new TelegramHttpGateway(properties,new ObjectMapper(),client);
    @SuppressWarnings("unchecked") void response(int status,String body) throws Exception {
        HttpResponse<String> response=mock(HttpResponse.class);when(response.statusCode()).thenReturn(status);when(response.body()).thenReturn(body);
        when(client.send(any(HttpRequest.class),any(HttpResponse.BodyHandler.class))).thenReturn(response);
    }
    @Test void returnsProviderMessageIdAndUsesOnlyAllowedMethods() throws Exception {
        response(200,"{\"ok\":true,\"result\":{\"message_id\":91}}");
        assertThat(gateway.send("sendMessage",42,"question")).isEqualTo(91);
        assertThatThrownBy(()->gateway.send("deleteMessage",42,"x")).hasMessageContaining("INVALID_METHOD");
    }
    @Test void rateLimitKeepsRetryAfterAndTransportErrorsRedactSecretAndPrivateContent() throws Exception {
        response(429,"{\"ok\":false,\"error_code\":429,\"parameters\":{\"retry_after\":12}}");
        assertThatThrownBy(()->gateway.send("sendMessage",42,"private answer")).isInstanceOfSatisfying(TelegramGateway.SendFailure.class,
                error->{assertThat(error.retryAfter()).isEqualTo(12);assertThat(error.uncertain()).isFalse();});
        when(client.send(any(HttpRequest.class),any(HttpResponse.BodyHandler.class))).thenThrow(new java.io.IOException("token="+properties.botToken()));
        assertThatThrownBy(()->gateway.send("sendAudio",42,"private answer")).isInstanceOfSatisfying(TelegramGateway.SendFailure.class,
                error->{assertThat(error.uncertain()).isTrue();assertThat(error.getCause()).isNull();assertThat(error.toString()).doesNotContain(properties.botToken(),"private answer");});
    }
    @Test void sendsStoredFormattingAndTreatsNoConnectionAsRetryable() throws Exception {
        response(200,"{\"ok\":true,\"result\":{\"message_id\":92}}");
        gateway.send("sendMessage",42,new TelegramMessage("<b>x</b>",java.util.List.of(java.util.List.of(new TelegramMessage.Button("A","hoc"))),1).stored());
        var request=org.mockito.ArgumentCaptor.forClass(HttpRequest.class);verify(client).send(request.capture(),any());
        var json=new ObjectMapper().readTree(body(request.getValue()));
        assertThat(json.path("chat_id").asLong()).isEqualTo(42);assertThat(json.path("text").asText()).isEqualTo("<b>x</b>");assertThat(json.path("parse_mode").asText()).isEqualTo("HTML");
        assertThat(json.at("/reply_markup/inline_keyboard/0/0/callback_data").asText()).isEqualTo("hoc");assertThat(json.has("position")).isFalse();
        when(client.send(any(HttpRequest.class),any(HttpResponse.BodyHandler.class))).thenThrow(new java.net.ConnectException("offline"));
        assertThatThrownBy(()->gateway.send("sendMessage",42,"x")).isInstanceOfSatisfying(TelegramGateway.SendFailure.class,error->{assertThat(error.uncertain()).isFalse();assertThat(error.retryAfter()).isEqualTo(60);});
    }
    private String body(HttpRequest request) {
        var subscriber=HttpResponse.BodySubscribers.ofString(java.nio.charset.StandardCharsets.UTF_8);
        request.bodyPublisher().orElseThrow().subscribe(new java.util.concurrent.Flow.Subscriber<java.nio.ByteBuffer>() {
            public void onSubscribe(java.util.concurrent.Flow.Subscription s) { subscriber.onSubscribe(s); }
            public void onNext(java.nio.ByteBuffer b) { subscriber.onNext(java.util.List.of(b)); }
            public void onError(Throwable t) { subscriber.onError(t); }
            public void onComplete() { subscriber.onComplete(); }
        });
        return subscriber.getBody().toCompletableFuture().join();
    }
}
