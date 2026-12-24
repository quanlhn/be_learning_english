package com.learningenglish.shadowing;

import java.sql.Timestamp;
import java.time.Instant;
import java.util.*;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionSynchronizationManager;

/** Trusted authoring boundary for shared, immutable model audio and shadowing segments. */
@Service
public class ShadowingMediaAuthoringService {
    private final JdbcTemplate jdbc;
    private final RecordingStorage storage;
    public ShadowingMediaAuthoringService(JdbcTemplate jdbc,RecordingStorage storage) { this.jdbc=jdbc;this.storage=storage; }
    public record Audio(UUID id,int durationMs,int sizeBytes) { }
    public record Segment(int startMs,int endMs,String text,String focusNote) { }
    public Audio store(byte[] wav) {
        transaction();if(wav.length>10485760) { throw ShadowingProblem.invalid("Model audio exceeds 10 MiB."); }
        int duration=WavAudio.duration(wav,300,false);UUID id=UUID.randomUUID();
        jdbc.update("INSERT INTO shadowing_media(id,content_type,size_bytes,duration_ms,sha256,created_at) VALUES (?,'audio/wav',?,?,?,?)",id,wav.length,duration,ShadowingService.hash(wav),Timestamp.from(Instant.now()));
        storage.write(id,wav);return new Audio(id,duration,wav.length);
    }
    /** Imported recordings use an ID derived from their bytes, so the same file is stored only once. */
    public Audio storeOnce(UUID id,byte[] wav) {
        transaction();var existing=jdbc.query("SELECT duration_ms,size_bytes FROM shadowing_media WHERE id=? AND deleted_at IS NULL",(rs,n)->new Audio(id,rs.getInt(1),rs.getInt(2)),id);
        if(!existing.isEmpty()) { return existing.get(0); }
        if(wav.length>10485760) { throw ShadowingProblem.invalid("Model audio exceeds 10 MiB."); }
        int duration=WavAudio.duration(wav,300,false);
        jdbc.update("INSERT INTO shadowing_media(id,content_type,size_bytes,duration_ms,sha256,created_at) VALUES (?,'audio/wav',?,?,?,?)",id,wav.length,duration,ShadowingService.hash(wav),Timestamp.from(Instant.now()));
        storage.write(id,wav);return new Audio(id,duration,wav.length);
    }
    public byte[] bytes(UUID id) { return storage.read(id); }
    public void publish(UUID version,UUID media,String locale,String text,String credit,String hash,List<Segment> segments) {
        transaction();jdbc.update("INSERT INTO shadowing_exercise_version(question_version_id,media_id,locale,reference_text,content_hash,source_credit,created_at) VALUES (?,?,?,?,?,?,CURRENT_TIMESTAMP)",version,media,locale,text,hash,credit);
        int position=0;for(var segment:segments) {
            jdbc.update("INSERT INTO shadowing_segment(id,question_version_id,position,start_ms,end_ms,reference_text,focus_note) VALUES (?,?,?,?,?,?,?)",UUID.randomUUID(),version,++position,segment.startMs(),segment.endMs(),segment.text(),segment.focusNote());
        }
    }
    private void transaction() { if(!TransactionSynchronizationManager.isActualTransactionActive()) { throw new IllegalStateException("Authoring requires a transaction."); } }
}
