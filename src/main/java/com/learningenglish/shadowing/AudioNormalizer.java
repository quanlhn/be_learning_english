package com.learningenglish.shadowing;

import java.io.IOException;
import java.nio.file.*;
import java.util.concurrent.TimeUnit;
import org.springframework.stereotype.Component;

@Component
public class AudioNormalizer {
    private final ShadowingSettings settings;
    public AudioNormalizer(ShadowingSettings settings) { this.settings=settings; }
    public record Audio(byte[] bytes, int durationMs) { }
    public Audio normalize(byte[] input) {
        if (input.length>settings.maxBytes()) { throw new ShadowingProblem(org.springframework.http.HttpStatus.PAYLOAD_TOO_LARGE,"AUDIO_TOO_LARGE","Recording exceeds the upload limit."); }
        if (WavAudio.isWav(input)) { return new Audio(input,WavAudio.duration(input,settings.maxDurationSeconds(),true)); }
        // Do not pass playlists or arbitrary files to FFmpeg: force an allowed demuxer from magic bytes.
        String format=input.length>=4 && (input[0]&255)==0x1a && (input[1]&255)==0x45 && (input[2]&255)==0xdf && (input[3]&255)==0xa3?"matroska":
                input.length>=8 && input[4]=='f' && input[5]=='t' && input[6]=='y' && input[7]=='p'?"mov":
                input.length>=4 && input[0]=='O' && input[1]=='g' && input[2]=='g' && input[3]=='S'?"ogg":null;
        if(format==null) { throw ShadowingProblem.invalid("Unsupported audio container."); }
        if (settings.ffmpeg().isBlank()) { throw ShadowingProblem.invalid("Upload mono PCM WAV at 16 kHz. Compressed audio requires server FFmpeg configuration."); }
        Path dir=null; Process process=null;
        try {
            dir=Files.createTempDirectory("shadowing-"); var source=dir.resolve("input"); var output=dir.resolve("output.wav");
            Files.write(source,input);
            process=new ProcessBuilder(settings.ffmpeg(),"-nostdin","-hide_banner","-loglevel","error",
                    "-protocol_whitelist","file,pipe","-f",format,"-i",source.toString(),"-map","0:a:0","-vn",
                    "-ac","1","-ar","16000","-c:a","pcm_s16le","-t",Integer.toString(settings.maxDurationSeconds()+1),
                    "-fs",Integer.toString((settings.maxDurationSeconds()+2)*32000+4096),"-y",output.toString())
                    .redirectOutput(ProcessBuilder.Redirect.DISCARD).redirectError(ProcessBuilder.Redirect.DISCARD).start();
            if (!process.waitFor(15,TimeUnit.SECONDS) || process.exitValue()!=0) { throw ShadowingProblem.invalid("Audio conversion failed or timed out."); }
            byte[] bytes=Files.readAllBytes(output); return new Audio(bytes,WavAudio.duration(bytes,settings.maxDurationSeconds(),true));
        } catch (IOException failure) { throw ShadowingProblem.invalid("Audio conversion is unavailable."); }
        catch (InterruptedException failure) { Thread.currentThread().interrupt(); throw ShadowingProblem.invalid("Audio conversion was interrupted."); }
        finally {
            if (process!=null && process.isAlive()) { process.destroyForcibly(); }
            if(dir!=null) { for(String file:java.util.List.of("input","output.wav")) { try { Files.deleteIfExists(dir.resolve(file)); } catch(IOException ignored) { } }
                try { Files.deleteIfExists(dir); } catch(IOException ignored) { } }
        }
    }
}
