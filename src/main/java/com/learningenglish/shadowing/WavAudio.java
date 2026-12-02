package com.learningenglish.shadowing;

import java.nio.*;
import java.nio.charset.StandardCharsets;

/** Validates actual RIFF chunks, not the client MIME type or filename. */
public final class WavAudio {
    private WavAudio() { }
    public static int duration(byte[] bytes, int maxSeconds, boolean requireSpeech) {
        if (bytes.length < 44 || !tag(bytes,0,"RIFF") || !tag(bytes,8,"WAVE")) {
            throw ShadowingProblem.invalid("Use a valid PCM WAV recording.");
        }
        var b=ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN);
        if (Integer.toUnsignedLong(b.getInt(4))+8 != bytes.length) { throw ShadowingProblem.invalid("Invalid WAV size."); }
        boolean format=false; int dataOffset=-1, dataSize=0, pos=12;
        while (pos+8<=bytes.length) {
            long length=Integer.toUnsignedLong(b.getInt(pos+4));
            if (length>bytes.length-pos-8) { throw ShadowingProblem.invalid("Truncated WAV recording."); }
            if (tag(bytes,pos,"fmt ")) {
                if (format || length<16 || b.getShort(pos+8)!=1 || b.getShort(pos+10)!=1
                        || b.getInt(pos+12)!=16000 || b.getInt(pos+16)!=32000
                        || b.getShort(pos+20)!=2 || b.getShort(pos+22)!=16) {
                    throw ShadowingProblem.invalid("WAV must contain mono 16-bit PCM at 16 kHz.");
                }
                format=true;
            }
            if (tag(bytes,pos,"data")) {
                if (dataOffset!=-1) { throw ShadowingProblem.invalid("Multiple WAV data chunks are not supported."); }
                dataOffset=pos+8; dataSize=(int)length;
            }
            pos+=(int)(8+length+(length%2));
        }
        int duration=(int)(dataSize/32L);
        if (!format || dataOffset<0 || dataSize%2!=0 || duration<250 || duration>maxSeconds*1000 || pos!=bytes.length) {
            throw ShadowingProblem.invalid("Recording must last between 0.25 seconds and "+maxSeconds+" seconds.");
        }
        if (requireSpeech) {
            double sum=0;
            for (int i=dataOffset;i<dataOffset+dataSize;i+=2) { double sample=b.getShort(i)/32768.0; sum+=sample*sample; }
            if (Math.sqrt(sum/(dataSize/2.0))<0.001) { throw ShadowingProblem.invalid("Recording is silent or too quiet. Check your microphone."); }
        }
        return duration;
    }
    public static boolean isWav(byte[] bytes) { return bytes.length>=12 && tag(bytes,0,"RIFF") && tag(bytes,8,"WAVE"); }
    private static boolean tag(byte[] bytes,int offset,String text) {
        byte[] tag=text.getBytes(StandardCharsets.US_ASCII);
        for(int i=0;i<4;i++) { if(bytes[offset+i]!=tag[i]) { return false; } } return true;
    }
}
