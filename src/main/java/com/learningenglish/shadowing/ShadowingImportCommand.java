package com.learningenglish.shadowing;

import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.*;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.learningenglish.account.EnglishLevel;
import com.learningenglish.learning.ShadowingContentAuthoringService;
import org.flywaydb.core.Flyway;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.*;
import org.springframework.transaction.support.TransactionTemplate;

/** Reviewed operator-only import. Does not start HTTP, workers, or run migrations. */
public final class ShadowingImportCommand {
    private ShadowingImportCommand() { }
    public record Segment(int startMs,int endMs,String text,String focusNote) { }
    public record Manifest(UUID lessonId,String title,String objective,EnglishLevel level,String topicKey,String topicTitle,
            String locale,String audioFile,String sourceCredit,List<Segment> segments) { }
    public static void main(String[] args) {
        try {
            if(args.length<2 || !(args.length==2 && args[1].equals("--check") || args.length==3 && args[1].equals("--publish-reviewed"))) {
                throw new IllegalArgumentException("Usage: ShadowingImportCommand manifest.json --check | --publish-reviewed SHA256");
            }
            Path manifestFile=Path.of(args[0]).toAbsolutePath().normalize();var mapper=new ObjectMapper();
            byte[] manifestBytes=Files.readAllBytes(manifestFile);Manifest manifest=mapper.readValue(manifestBytes,Manifest.class);
            require(manifest.lessonId()!=null && manifest.level()!=null && text(manifest.title(),160) && text(manifest.objective(),2000)
                    && text(manifest.topicTitle(),160) && manifest.topicKey()!=null && manifest.topicKey().matches("[a-z0-9-]{1,80}")
                    && Set.of("en-US","en-GB").contains(manifest.locale()) && text(manifest.sourceCredit(),2000)
                    && manifest.audioFile()!=null && manifest.segments()!=null && !manifest.segments().isEmpty() && manifest.segments().size()<=50);
            Path directory=manifestFile.getParent().toRealPath();Path audioPath=directory.resolve(manifest.audioFile()).normalize().toRealPath();
            require(audioPath.startsWith(directory) && Files.size(audioPath)<=10*1024*1024);
            byte[] audio=Files.readAllBytes(audioPath);int duration=WavAudio.duration(audio,300,false);int previous=0;
            for(var segment:manifest.segments()) {
                require(segment.startMs()>=previous && segment.endMs()>segment.startMs() && segment.endMs()<=duration
                        && segment.endMs()-segment.startMs()<=20000 && text(segment.text(),1000)
                        && (segment.focusNote()==null || segment.focusNote().length()<=400));previous=segment.endMs();
            }
            String hash=ShadowingService.hash((new String(manifestBytes,StandardCharsets.UTF_8)+"\n"+ShadowingService.hash(audio)).getBytes(StandardCharsets.UTF_8));
            System.out.println("Reviewed content SHA-256: "+hash);
            if(args[1].equals("--check")) { return; }
            require(hash.equals(args[2]));
            var ds=new DriverManagerDataSource(required("DB_URL"),required("DB_USERNAME"),required("DB_PASSWORD"));
            require(ds.getUrl().startsWith("jdbc:postgresql:"));var flyway=Flyway.configure().dataSource(ds).locations("classpath:db/migration").cleanDisabled(true).load();
            flyway.validate();require(flyway.info().pending().length==0);
            var jdbc=new JdbcTemplate(ds);var author=new ShadowingContentAuthoringService(jdbc,mapper);
            new TransactionTemplate(new DataSourceTransactionManager(ds)).executeWithoutResult(status->publish(jdbc,author,manifest,audio,duration,hash));
            System.out.println("Published shadowing lesson: "+manifest.lessonId());
        } catch(Exception failure) {
            System.err.println("Shadowing import failed ("+failure.getClass().getSimpleName()+"). Check manifest, audio, reviewed hash, schema and database access privately.");System.exit(1);
        }
    }
    static void publish(JdbcTemplate jdbc,ShadowingContentAuthoringService author,Manifest m,byte[] audio,int duration,String hash) {
        // Same content ID serializes publication without taking any account or room locks.
        // The unique lesson/version keys also reject concurrent conflicting publications atomically.
        UUID version=UUID.nameUUIDFromBytes((m.lessonId()+":shadowing-v1").getBytes(StandardCharsets.UTF_8));
        var existing=jdbc.query("SELECT content_hash FROM shadowing_exercise_version WHERE question_version_id=?",(rs,n)->rs.getString(1),version);
        if(!existing.isEmpty()) { require(existing.get(0).equals(hash));return; }
        String text=m.segments().stream().map(Segment::text).reduce((a,b)->a+" "+b).orElseThrow();
        author.publish(m.lessonId(),version,m.title(),m.objective(),m.level(),m.topicKey(),m.topicTitle(),text);
        UUID media=UUID.randomUUID();var now=Timestamp.from(Instant.now());
        jdbc.update("INSERT INTO shadowing_media(id,content_type,size_bytes,duration_ms,sha256,payload,created_at) VALUES (?,'audio/wav',?,?,?,?,?)",media,audio.length,duration,ShadowingService.hash(audio),audio,now);
        jdbc.update("INSERT INTO shadowing_exercise_version(question_version_id,media_id,locale,reference_text,content_hash,source_credit,created_at) VALUES (?,?,?,?,?,?,?)",version,media,m.locale(),text,hash,m.sourceCredit(),now);
        int position=0;for(var segment:m.segments()) {
            jdbc.update("INSERT INTO shadowing_segment(id,question_version_id,position,start_ms,end_ms,reference_text,focus_note) VALUES (?,?,?,?,?,?,?)",
                    UUID.randomUUID(),version,++position,segment.startMs(),segment.endMs(),segment.text(),segment.focusNote());
        }
    }
    private static boolean text(String value,int max) { return value!=null && !value.isBlank() && value.length()<=max; }
    private static void require(boolean condition) { if(!condition) { throw new IllegalArgumentException("Invalid shadowing content or conflicting publication."); } }
    private static String required(String key) { String value=System.getenv(key);require(value!=null && !value.isBlank());return value; }
}
