package com.learningenglish.authoring;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.learningenglish.account.StudyArea;
import com.learningenglish.account.security.AccessTokenService;
import com.learningenglish.learning.AdminContentPublisher;
import com.learningenglish.learning.LessonKind;
import com.learningenglish.learning.QuestionDefinition;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import static com.learningenglish.authoring.AuthoringProblem.require;

/** Imports one lesson per transaction. Unchanged lessons are skipped, changed ones keep their ID. */
@Service
public class LessonPackImportService {
    public enum Outcome { CREATED, UPDATED, UNCHANGED }
    /** word-v3-animals-… belongs to the family word-v3-. */
    private static final java.util.regex.Pattern FAMILY=java.util.regex.Pattern.compile("^[a-z]+-v[0-9]+-");
    private final JdbcTemplate jdbc;
    private final ObjectMapper mapper;
    private final AuthoringService authoring;
    public LessonPackImportService(JdbcTemplate jdbc,ObjectMapper mapper,AuthoringService authoring) { this.jdbc=jdbc;this.mapper=mapper;this.authoring=authoring; }

    /** Imported content is recorded under an existing administrator. */
    public UUID importer() {
        return jdbc.query("SELECT account_id FROM account_role WHERE role='ADMIN' ORDER BY account_id LIMIT 1",(rs,n)->rs.getObject(1,UUID.class))
                .stream().findFirst().orElseThrow(()->new IllegalStateException("Create an administrator before importing lessons."));
    }

    @Transactional public Outcome importLesson(UUID actor,LessonPack.Lesson lesson,Path audioDirectory) throws IOException {
        require(lesson.key()!=null && lesson.key().matches("[a-z0-9-]{1,100}") && lesson.questions()!=null && !lesson.questions().isEmpty(),"Invalid lesson key or empty lesson.");
        Map<String,byte[]> audio=new LinkedHashMap<>();
        for(var question:lesson.questions()) {
            if(question.audio()!=null && !audio.containsKey(question.audio())) { audio.put(question.audio(),read(audioDirectory,question.audio())); }
        }
        var fingerprint=new StringBuilder(mapper.writeValueAsString(lesson));
        audio.values().forEach(bytes->fingerprint.append('\n').append(mediaId(bytes)));
        String hash=AccessTokenService.hash(fingerprint.toString());
        var previous=jdbc.query("SELECT content_hash,published FROM learning_lesson WHERE lesson_key=?",(rs,n)->rs.getBoolean(2)?rs.getString(1):"",lesson.key());
        if(!previous.isEmpty() && hash.equals(previous.get(0))) { return Outcome.UNCHANGED; }

        var questions=new ArrayList<AuthoringDtos.Draft>();
        for(int i=0;i<lesson.questions().size();i++) {
            var question=lesson.questions().get(i);var definition=question.definition();UUID media=null;
            if(question.audio()!=null) {
                byte[] bytes=audio.get(question.audio());media=mediaId(bytes);
                authoring.importMedia(actor,media,limit(question.audio(),160),question.audioCredit(),bytes);
                var p=definition.prompt();
                definition=new QuestionDefinition(definition.type(),new QuestionDefinition.Prompt(p.instruction(),p.text(),p.context(),p.options(),p.tiles(),p.sentences(),p.errorSegments(),"/api/learning/media/"+media),
                        definition.rules(),definition.explanation(),definition.example(),definition.transcript(),definition.hint());
            }
            questions.add(authoring.importApproved(actor,"lesson:"+lesson.key()+":"+(i+1),new AuthoringDtos.QuestionInput(lesson.area(),lesson.level(),question.templateKey(),
                    question.title(),question.knowledgeKey(),question.knowledgeTitle(),definition,media,question.locale(),question.segments(),null)));
        }
        UUID id=authoring.importLesson(actor,new AdminContentPublisher.PackLesson(lesson.key(),hash,lesson.title(),lesson.objective(),lesson.area(),lesson.level(),lesson.topicKey(),lesson.topicTitle(),
                lesson.topicPosition(),lesson.lessonPosition(),lesson.estimatedMinutes(),lesson.theory(),
                lesson.area()!=StudyArea.VOCABULARY?null:lesson.kind()==null?LessonKind.ofTopic(lesson.topicKey()):lesson.kind(),lesson.parentTopicKey(),lesson.parentTopicTitle(),lesson.topicGroupTitle()),questions);
        jdbc.update("DELETE FROM learning_content_source WHERE lesson_id=?",id);
        for(var source:lesson.sources()==null?List.<LessonPack.Source>of():lesson.sources()) {
            jdbc.update("INSERT INTO learning_content_source(source_kind,source_key,lesson_id,title,credit,source_url,used_at) VALUES (?,?,?,?,?,?,CURRENT_TIMESTAMP)",
                    source.kind(),source.key(),id,source.title(),source.credit(),source.url());
        }
        return previous.isEmpty()?Outcome.CREATED:Outcome.UPDATED;
    }

    /** Hides lessons that no pack owns in these skills. Rows, attempts and review items stay in place. */
    @Transactional public int hidePreviousLessons(Collection<String> areas) {
        int hidden=0;
        for(String area:areas) {
            jdbc.update("UPDATE learning_question_version SET retired=TRUE WHERE area=? AND retired=FALSE AND id NOT IN (SELECT q.question_version_id FROM learning_lesson_question q JOIN learning_lesson l ON l.id=q.lesson_id WHERE l.lesson_key IS NOT NULL)",area);
            hidden+=jdbc.update("UPDATE learning_lesson SET published=FALSE WHERE area=? AND lesson_key IS NULL AND published=TRUE",area);
        }
        return hidden;
    }

    /**
     * Hides lessons of the same families (the key up to its version, such as word-v3-) that a rebuilt pack no longer has.
     * Rows, attempts and review items stay in place.
     */
    @Transactional public int hideMissingLessons(Set<String> keys) {
        var families=new TreeSet<String>();
        for(String key:keys) { var match=FAMILY.matcher(key);if(match.find()) { families.add(match.group()); } }
        int hidden=0;
        for(String family:families) {
            for(String key:jdbc.queryForList("SELECT lesson_key FROM learning_lesson WHERE published=TRUE AND lesson_key LIKE ?",String.class,family+"%")) {
                if(keys.contains(key)) { continue; }
                hidden+=jdbc.update("UPDATE learning_lesson SET published=FALSE WHERE lesson_key=?",key);
                jdbc.update("UPDATE learning_question_version SET retired=TRUE WHERE retired=FALSE AND id IN (SELECT q.question_version_id FROM learning_lesson_question q JOIN learning_lesson l ON l.id=q.lesson_id WHERE l.lesson_key=?) "
                        +"AND id NOT IN (SELECT q.question_version_id FROM learning_lesson_question q JOIN learning_lesson l ON l.id=q.lesson_id WHERE l.published=TRUE)",key);
            }
        }
        return hidden;
    }

    private static UUID mediaId(byte[] wav) { return UUID.nameUUIDFromBytes(wav); }
    private static byte[] read(Path directory,String name) throws IOException {
        Path root=directory.toRealPath(),file=root.resolve(name).normalize();
        require(file.startsWith(root) && Files.isRegularFile(file),"Missing audio file: "+name);
        return Files.readAllBytes(file);
    }
    private static String limit(String value,int length) { return value.length()<=length?value:value.substring(0,length); }
}
