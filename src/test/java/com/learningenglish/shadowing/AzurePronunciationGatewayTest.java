package com.learningenglish.shadowing;

import java.io.*;
import java.net.http.*;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.concurrent.*;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class AzurePronunciationGatewayTest {
    @Test @SuppressWarnings("unchecked") void sendsDocumentedHeadersAndKeepsCredentialsOnlyOnServer() throws Exception {
        var http=mock(HttpClient.class);HttpResponse<byte[]> response=mock(HttpResponse.class);
        when(response.statusCode()).thenReturn(200);
        when(response.body()).thenReturn("{\"RecognitionStatus\":\"Success\",\"NBest\":[{\"AccuracyScore\":90,\"PronScore\":88}]}".getBytes(StandardCharsets.UTF_8));
        when(http.sendAsync(any(HttpRequest.class),any(HttpResponse.BodyHandler.class))).thenReturn(CompletableFuture.completedFuture(response));
        var mapper=new ObjectMapper();var settings=new ShadowingSettings(2097152,30,7,100,30,"",true,"eastus","test-only-key",true,false,"",60,200);
        var gateway=new AzurePronunciationGateway(settings,mapper,http);gateway.assess(WavAudioTest.wav(1),"Good morning.","en-US");
        var capture=ArgumentCaptor.forClass(HttpRequest.class);verify(http).sendAsync(capture.capture(),any(HttpResponse.BodyHandler.class));
        var request=capture.getValue();assertThat(request.uri().getHost()).isEqualTo("eastus.stt.speech.microsoft.com");
        assertThat(request.headers().firstValue("Ocp-Apim-Subscription-Key")).contains("test-only-key");
        var config=mapper.readTree(Base64.getDecoder().decode(request.headers().firstValue("Pronunciation-Assessment").orElseThrow()));
        assertThat(config.path("ReferenceText").asText()).isEqualTo("Good morning.");assertThat(config.path("EnableProsodyAssessment").asBoolean()).isTrue();
        assertThat(settings.toString()).doesNotContain("test-only-key");
    }
    @Test @SuppressWarnings("unchecked") void providerAuthFailureIsSanitizedAndDoesNotRetry() throws Exception {
        var http=mock(HttpClient.class);HttpResponse<byte[]> response=mock(HttpResponse.class);
        when(response.statusCode()).thenReturn(401);when(response.body()).thenReturn("private provider message".getBytes(StandardCharsets.UTF_8));
        when(http.sendAsync(any(HttpRequest.class),any(HttpResponse.BodyHandler.class))).thenReturn(CompletableFuture.completedFuture(response));
        var gateway=new AzurePronunciationGateway(new ShadowingSettings(2097152,30,7,100,30,"",true,"eastus","test-only-key",false,false,"",60,200),new ObjectMapper(),http);
        assertThatThrownBy(()->gateway.assess(WavAudioTest.wav(1),"Good morning.","en-US"))
                .isInstanceOfSatisfying(PronunciationAssessmentGateway.Failure.class,failure->{assertThat(failure.code).isEqualTo("PROVIDER_CONFIGURATION");assertThat(failure.retryable).isFalse();})
                .hasMessage("PROVIDER_CONFIGURATION");
    }
    @Test void stopsReadingAnOversizedProviderResponse() {
        var body=new AzurePronunciationGateway.LimitedBody();var subscription=mock(java.util.concurrent.Flow.Subscription.class);
        body.onSubscribe(subscription);body.onNext(java.util.List.of(java.nio.ByteBuffer.allocate(1048577)));
        verify(subscription).cancel();assertThat(body.getBody().toCompletableFuture()).isCompletedExceptionally();
    }
    @Test @SuppressWarnings("unchecked") void timeoutCancelsTheWholeRequestIncludingResponseBody() throws Exception {
        var http=mock(HttpClient.class);
        var pending=new CompletableFuture<HttpResponse<byte[]>>() {
            @Override public HttpResponse<byte[]> get(long timeout,TimeUnit unit) throws TimeoutException { throw new TimeoutException(); }
        };
        when(http.sendAsync(any(HttpRequest.class),any(HttpResponse.BodyHandler.class))).thenReturn(pending);
        var gateway=new AzurePronunciationGateway(new ShadowingSettings(2097152,30,7,100,30,"",true,"eastus","test-only",false,false,"",60,200),new ObjectMapper(),http);
        assertThatThrownBy(()->gateway.assess(WavAudioTest.wav(1),"Good morning.","en-US")).hasMessage("ASSESSMENT_TIMEOUT");
        assertThat(pending.isCancelled()).isTrue();
    }
    @Test @SuppressWarnings("unchecked") void usesTheNamedResourceWhenOneIsConfiguredAndRejectsAnythingThatIsNotAName() throws Exception {
        var http=mock(HttpClient.class);HttpResponse<byte[]> response=mock(HttpResponse.class);
        when(response.statusCode()).thenReturn(200);when(response.body()).thenReturn("{\"RecognitionStatus\":\"Success\",\"NBest\":[{\"AccuracyScore\":90,\"PronScore\":88}]}".getBytes(StandardCharsets.UTF_8));
        when(http.sendAsync(any(HttpRequest.class),any(HttpResponse.BodyHandler.class))).thenReturn(CompletableFuture.completedFuture(response));
        new AzurePronunciationGateway(new ShadowingSettings(2097152,30,7,100,30,"",true,"eastus","test-only",false,false,"my-speech",60,200),new ObjectMapper(),http).assess(WavAudioTest.wav(1),"Good morning.","en-US");
        var capture=ArgumentCaptor.forClass(HttpRequest.class);verify(http).sendAsync(capture.capture(),any(HttpResponse.BodyHandler.class));
        assertThat(capture.getValue().uri().toString()).startsWith("https://my-speech.cognitiveservices.azure.com/stt/speech/recognition/conversation/cognitiveservices/v1?language=en-US");
        for(String bad:java.util.List.of("evil.example.com/x","https://my-speech","a b","-x")) {
            assertThatThrownBy(()->new ShadowingSettings(2097152,30,7,100,30,"",true,"eastus","test-only",false,false,bad,60,200)).isInstanceOf(IllegalArgumentException.class);
        }
    }
}
