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
}
