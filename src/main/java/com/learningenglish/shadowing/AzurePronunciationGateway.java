package com.learningenglish.shadowing;

import java.io.*;
import java.net.*;
import java.net.http.*;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.*;
import java.nio.ByteBuffer;
import java.util.concurrent.*;
import java.util.concurrent.Flow;
import com.fasterxml.jackson.databind.*;
import com.learningenglish.shadowing.ShadowingDtos.*;
import org.springframework.stereotype.Component;

/** Short, scripted assessment through the documented Azure REST API; no client-side credentials. */
@Component
public class AzurePronunciationGateway implements PronunciationAssessmentGateway {
    private final ShadowingSettings settings;
    private final ObjectMapper mapper;
    private final HttpClient http;
    @org.springframework.beans.factory.annotation.Autowired
    public AzurePronunciationGateway(ShadowingSettings settings,ObjectMapper mapper) {
        this(settings,mapper,HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10)).followRedirects(HttpClient.Redirect.NEVER).build());
    }
    AzurePronunciationGateway(ShadowingSettings settings,ObjectMapper mapper,HttpClient http) { this.settings=settings;this.mapper=mapper;this.http=http; }
    @Override public Scores assess(byte[] wav,String referenceText,String locale) {
        if(!settings.assessmentEnabled()) { throw new Failure("ASSESSMENT_DISABLED",false); }
        CompletableFuture<HttpResponse<byte[]>> pending=null;
        try {
            var config=new LinkedHashMap<String,Object>();config.put("ReferenceText",referenceText);config.put("GradingSystem","HundredMark");
            config.put("Granularity","Phoneme");config.put("Dimension","Comprehensive");config.put("EnableMiscue",true);
            config.put("EnableProsodyAssessment",settings.prosody() && locale.equals("en-US"));
            String header=Base64.getEncoder().encodeToString(mapper.writeValueAsBytes(config));
            String host=settings.azureResource().isEmpty()?settings.azureRegion()+".stt.speech.microsoft.com/speech":settings.azureResource()+".cognitiveservices.azure.com/stt/speech";
            var uri=URI.create("https://"+host+"/recognition/conversation/cognitiveservices/v1?language="
                    +URLEncoder.encode(locale,StandardCharsets.UTF_8)+"&format=detailed");
            var request=HttpRequest.newBuilder(uri).timeout(Duration.ofSeconds(35)).header("Ocp-Apim-Subscription-Key",settings.azureKey())
                    .header("Pronunciation-Assessment",header).header("Content-Type","audio/wav; codecs=audio/pcm; samplerate=16000")
                    .header("Accept","application/json").POST(HttpRequest.BodyPublishers.ofByteArray(wav)).build();
            pending=http.sendAsync(request,info->new LimitedBody());
            // Covers receipt of the entire response, including a stalled body after HTTP headers.
            var response=pending.get(40,TimeUnit.SECONDS);
            if(response.statusCode()!=200) {
                throw new Failure(response.statusCode()==429?"PROVIDER_BUSY":response.statusCode()==401||response.statusCode()==403?"PROVIDER_CONFIGURATION":"PROVIDER_ERROR",response.statusCode()==429||response.statusCode()==503);
            }
            return parse(mapper.readTree(response.body()));
        } catch(TimeoutException failure) { throw new Failure("ASSESSMENT_TIMEOUT",false); }
        catch(ExecutionException failure) {
            throw new Failure(failure.getCause() instanceof HttpTimeoutException?"ASSESSMENT_TIMEOUT":"PROVIDER_UNAVAILABLE",false);
        }
        catch(InterruptedException failure) { Thread.currentThread().interrupt();throw new Failure("ASSESSMENT_INTERRUPTED",false); }
        catch(IOException|IllegalArgumentException failure) { throw new Failure("PROVIDER_UNAVAILABLE",false); }
        finally { if(pending!=null && !pending.isDone()) { pending.cancel(true); } }
    }
    static final class LimitedBody implements HttpResponse.BodySubscriber<byte[]> {
        private final CompletableFuture<byte[]> result=new CompletableFuture<>();
        private final ByteArrayOutputStream bytes=new ByteArrayOutputStream();
        private Flow.Subscription subscription;
        @Override public CompletionStage<byte[]> getBody() { return result; }
        @Override public void onSubscribe(Flow.Subscription value) { subscription=value;value.request(1); }
        @Override public void onNext(List<ByteBuffer> buffers) {
            for(var buffer:buffers) {
                if(buffer.remaining()>1048576-bytes.size()) {
                    subscription.cancel();result.completeExceptionally(new IOException("Response size limit exceeded."));return;
                }
                byte[] chunk=new byte[buffer.remaining()];buffer.get(chunk);bytes.writeBytes(chunk);
            } subscription.request(1);
        }
        @Override public void onError(Throwable failure) { result.completeExceptionally(failure); }
        @Override public void onComplete() { result.complete(bytes.toByteArray()); }
    }
    Scores parse(JsonNode root) {
        if(!"Success".equals(root.path("RecognitionStatus").asText()) || root.path("NBest").isEmpty()) { throw new Failure("SPEECH_NOT_RECOGNIZED",false); }
        var best=root.path("NBest").get(0);var full=assessment(best);List<Word> words=new ArrayList<>();
        for(var word:best.path("Words")) {
            var detail=assessment(word);List<Phoneme> phonemes=new ArrayList<>();
            for(var phoneme:word.path("Phonemes")) { phonemes.add(new Phoneme(phoneme.path("Phoneme").asText(),score(assessment(phoneme),"AccuracyScore"))); }
            words.add(new Word(word.path("Word").asText(),score(detail,"AccuracyScore"),detail.path("ErrorType").asText("None"),
                    word.path("Offset").asLong()/10000,word.path("Duration").asLong()/10000,phonemes));
        }
        Double accuracy=score(full,"AccuracyScore"),overall=score(full,"PronScore");
        if(accuracy==null || overall==null) { throw new Failure("PROVIDER_RESPONSE_INVALID",false); }
        return new Scores(overall,accuracy,score(full,"FluencyScore"),score(full,"CompletenessScore"),score(full,"ProsodyScore"),best.path("Display").asText(root.path("DisplayText").asText()),words);
    }
    private JsonNode assessment(JsonNode node) { return node.has("PronunciationAssessment")?node.path("PronunciationAssessment"):node; }
    private Double score(JsonNode node,String key) {
        if(!node.path(key).isNumber()) { return null; } double score=node.path(key).asDouble();
        if(!Double.isFinite(score)||score<0||score>100) { throw new Failure("PROVIDER_RESPONSE_INVALID",false); } return score;
    }
}
