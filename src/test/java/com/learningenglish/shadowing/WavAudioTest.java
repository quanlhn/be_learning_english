package com.learningenglish.shadowing;

import java.nio.*;
import java.nio.charset.StandardCharsets;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import static org.assertj.core.api.Assertions.*;

class WavAudioTest {
    static byte[] wav(int seconds) {
        var buffer=ByteBuffer.allocate(44+seconds*32000).order(ByteOrder.LITTLE_ENDIAN);
        buffer.put("RIFF".getBytes(StandardCharsets.US_ASCII)).putInt(buffer.capacity()-8).put("WAVEfmt ".getBytes(StandardCharsets.US_ASCII))
                .putInt(16).putShort((short)1).putShort((short)1).putInt(16000).putInt(32000).putShort((short)2).putShort((short)16)
                .put("data".getBytes(StandardCharsets.US_ASCII)).putInt(seconds*32000);
        for(int i=0;i<seconds*16000;i++) { buffer.putShort((short)(Math.sin(i*2*Math.PI*220/16000)*8000)); }
        return buffer.array();
    }
    @Test void validatesDurationFromActualPcmAndRejectsMalformedSilentAndOversizedAudio() {
        assertThat(WavAudio.duration(wav(30),30,true)).isEqualTo(30000);
        assertThatThrownBy(()->WavAudio.duration(wav(31),30,true)).isInstanceOf(ShadowingProblem.class);
        byte[] silent=wav(1);java.util.Arrays.fill(silent,44,silent.length,(byte)0);
        assertThatThrownBy(()->WavAudio.duration(silent,30,true)).isInstanceOf(ShadowingProblem.class);
        byte[] stereo=wav(1);stereo[22]=2;
        assertThatThrownBy(()->WavAudio.duration(stereo,30,true)).isInstanceOf(ShadowingProblem.class);
        byte[] truncated=java.util.Arrays.copyOf(wav(1),100);
        assertThatThrownBy(()->WavAudio.duration(truncated,30,true)).isInstanceOf(ShadowingProblem.class);
        assertThatThrownBy(()->WavAudio.duration("fake.wav".getBytes(StandardCharsets.UTF_8),30,true)).isInstanceOf(ShadowingProblem.class);
    }
    @Test void parsesBothDocumentedRestAndNestedSdkAssessmentShapes() throws Exception {
        var settings=new ShadowingSettings(2097152,30,7,100,30,"",false,"","",false,false,"",60,200);
        var mapper=new ObjectMapper();var gateway=new AzurePronunciationGateway(settings,mapper);
        var scores=gateway.parse(mapper.readTree("""
                {"RecognitionStatus":"Success","NBest":[{"Display":"Good morning.","AccuracyScore":81,"PronScore":80,"FluencyScore":79,"CompletenessScore":100,"Words":[{"Word":"good","AccuracyScore":70,"ErrorType":"Mispronunciation","Offset":1000000,"Duration":3000000,"Phonemes":[{"Phoneme":"g","AccuracyScore":65}]}]}]}
                """));
        assertThat(scores.accuracy()).isEqualTo(81);assertThat(scores.prosody()).isNull();
        assertThat(scores.words().get(0).offsetMs()).isEqualTo(100);
        assertThat(scores.words().get(0).phonemes().get(0).accuracy()).isEqualTo(65);
        var nested=gateway.parse(mapper.readTree("""
                {"RecognitionStatus":"Success","NBest":[{"PronunciationAssessment":{"AccuracyScore":90,"PronScore":88},"Words":[]}]}
                """));
        assertThat(nested.overall()).isEqualTo(88);
        assertThatThrownBy(()->gateway.parse(mapper.readTree("{\"RecognitionStatus\":\"NoMatch\"}"))).isInstanceOf(PronunciationAssessmentGateway.Failure.class);
        assertThatThrownBy(()->gateway.parse(mapper.readTree("{\"RecognitionStatus\":\"Success\",\"NBest\":[{\"AccuracyScore\":101,\"PronScore\":90}]}"))).isInstanceOf(PronunciationAssessmentGateway.Failure.class);
    }
}
