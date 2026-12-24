package com.learningenglish.authoring;

import java.nio.file.*;
import java.util.*;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.learningenglish.account.*;
import com.learningenglish.learning.*;
import com.learningenglish.learning.LearningDtos.*;
import com.learningenglish.learning.QuestionDefinition.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;
import static org.assertj.core.api.Assertions.*;

@SpringBootTest(properties={"app.shadowing.worker-enabled=false","app.telegram.worker-enabled=false","app.matches.scheduling-enabled=false"})
@ActiveProfiles("test") @Transactional
class LessonPackIT {
    @Autowired ObjectMapper mapper;
    @Autowired AuthoringValidator validator;
    @Autowired jakarta.validation.Validator beans;
    @Autowired QuestionGrader grader;
    @Autowired JdbcTemplate jdbc;
    @Autowired AccountService accounts;
    @Autowired AuthoringService authoring;
    @Autowired LessonPackImportService importer;
    @Autowired LearningService learning;
    @Autowired LearningGuideService guide;
    @TempDir Path directory;

    private UUID account(boolean admin) {
        var request=new RegistrationRequest(UUID.randomUUID()+"@example.com","test-lesson-pack-123");
        UUID id=(admin?accounts.registerAdmin(request):accounts.register(request)).id();
        accounts.replaceLearningPreferences(id,new LearningPreferencesRequest(EnglishLevel.B1,Map.of()));return id;
    }

    @Test void everyLessonInThePackIsValidExplainedAndGradable() throws Exception {
        Path root=Path.of("data/lesson-pack-v1/lessons");
        org.junit.jupiter.api.Assumptions.assumeTrue(Files.isDirectory(root),"Optional operator content pack is not part of the runtime Docker context");
        UUID admin=account(true),sound=UUID.randomUUID();authoring.importMedia(admin,sound,"Silence","Test fixture",longWav());
        var lessons=new EnumMap<StudyArea,Integer>(StudyArea.class);var keys=new HashSet<String>();
        List<Path> files;try(var list=Files.list(root)) { files=list.toList(); }
        for(Path file:files) for(var lesson:mapper.readValue(file.toFile(),LessonPack.class).lessons()) {
            assertThat(keys.add(lesson.key())).as(lesson.key()).isTrue();lessons.merge(lesson.area(),1,Integer::sum);
            assertThat(lesson.questions()).as(lesson.key()).hasSizeBetween(4,12);
            for(var question:lesson.questions()) {
                var d=question.definition();var p=d.prompt();boolean audio=question.audio()!=null;
                assertThat(d.explanation()).as(lesson.key()+" "+p.text()).hasSizeGreaterThan(40);
                assertThat(p.text()+d.explanation()+p.options()+p.tiles()+p.errorSegments()).as(lesson.key()).doesNotContain("|","*");
                assertThat(audio).isEqualTo(lesson.area()==StudyArea.LISTENING || lesson.area()==StudyArea.PRONUNCIATION);
                var definition=new QuestionDefinition(d.type(),new Prompt(p.instruction(),p.text(),p.context(),p.options(),p.tiles(),p.sentences(),p.errorSegments(),audio?"/api/learning/media/"+sound:null),d.rules(),d.explanation(),d.example(),d.transcript(),d.hint());
                var input=new AuthoringDtos.QuestionInput(lesson.area(),lesson.level(),question.templateKey(),question.title(),question.knowledgeKey(),question.knowledgeTitle(),definition,audio?sound:null,question.locale(),question.segments(),null);
                assertThat(beans.validate(input)).as(lesson.key()+" "+p.text()).isEmpty();
                assertThatCode(()->validator.validate(input)).as(lesson.key()+" "+p.text()).doesNotThrowAnyException();
                if(d.type()==QuestionType.SELF_RECORDING) { continue; }
                var r=d.rules();
                var answer=switch(d.type()) {
                    case SINGLE_CHOICE -> new Answer(r.correctOptionIds().get(0),null,null,null,null,null);
                    case READING_EVIDENCE -> new Answer(r.correctOptionIds().get(0),null,null,null,r.correctEvidenceIds().get(0),null);
                    case SENTENCE_ORDER -> new Answer(null,null,r.acceptedOrders().get(0),null,null,null);
                    case ERROR_CORRECTION -> new Answer(null,r.acceptedText().get(0),null,r.errorSegmentId(),null,null);
                    default -> new Answer(null,r.acceptedText().get(0),null,null,null,null);
                };
                assertThat(grader.grade(definition,answer).correct()).as(lesson.key()+" "+p.text()).isTrue();
                if(d.type()==QuestionType.SENTENCE_ORDER) {
                    assertThat(p.tiles().stream().map(Part::id).toList()).as("tiles must be shuffled: "+p.text()).isNotEqualTo(r.acceptedOrders().get(0));
                }
            }
        }
        assertThat(lessons.keySet()).containsExactlyInAnyOrder(StudyArea.GRAMMAR,StudyArea.PRONUNCIATION,StudyArea.READING,StudyArea.LISTENING);
        assertThat(lessons.values()).allMatch(count->count>=30);
    }

    @Test void importApprovesPublishesRecordsSourcesAndCanBeRepeated() throws Exception {
        UUID admin=account(true),learner=account(false);Files.write(directory.resolve("clip.wav"),AdminAuthoringFlowIT.wav());
        var fixtures=lesson("First explanation is long enough.");
        assertThat(importer.importLesson(admin,fixtures,directory)).isEqualTo(LessonPackImportService.Outcome.CREATED);
        assertThat(importer.importLesson(admin,fixtures,directory)).isEqualTo(LessonPackImportService.Outcome.UNCHANGED);
        UUID id=jdbc.queryForObject("SELECT id FROM learning_lesson WHERE lesson_key='test-pack'",UUID.class);
        var attempt=learning.start(learner,id,UUID.randomUUID());
        assertThat(importer.importLesson(admin,lesson("Second explanation replaces the first."),directory)).isEqualTo(LessonPackImportService.Outcome.UPDATED);
        assertThat(jdbc.queryForObject("SELECT id FROM learning_lesson WHERE lesson_key='test-pack'",UUID.class)).isEqualTo(id);
        // An attempt that already started keeps the version it was given.
        var result=learning.submit(learner,attempt.id(),1,new SubmitRequest(UUID.randomUUID(),new Answer("b",null,null,null,null,null)));
        assertThat(result.feedback().explanation()).startsWith("First");
        assertThat(authoring.sources(admin,null,"clip-source",0,20).items()).singleElement().satisfies(source->{
            assertThat(source.lessonId()).isEqualTo(id);assertThat(source.kind()).isEqualTo("AUDIO"); });
        var theory=guide.theory(id);
        assertThat(theory.theory().words()).extracting(TheoryWord::term).containsExactly("cat");
        assertThat(theory.sources()).extracting(SourceCredit::credit).containsExactly("Test credit");
    }

    @Test void hidingPreviousLessonsKeepsPackLessonsAndOtherSkills() throws Exception {
        UUID admin=account(true);Files.write(directory.resolve("clip.wav"),AdminAuthoringFlowIT.wav());
        importer.importLesson(admin,lesson("An explanation that is long enough."),directory);
        UUID old=old("LISTENING"),other=old("VOCABULARY");
        importer.hidePreviousLessons(List.of("LISTENING"));
        assertThat(published(old)).isFalse();assertThat(published(other)).isTrue();
        assertThat(jdbc.queryForObject("SELECT published FROM learning_lesson WHERE lesson_key='test-pack'",Boolean.class)).isTrue();
    }

    private boolean published(UUID id) { return jdbc.queryForObject("SELECT published FROM learning_lesson WHERE id=?",Boolean.class,id); }
    private UUID old(String area) {
        UUID id=UUID.randomUUID();
        jdbc.update("INSERT INTO learning_lesson(id,title,objective,example,topic_key,topic_title,area,english_level,published) VALUES (?,'Old','Old',NULL,'old','Old',?,'B1',TRUE)",id,area);return id;
    }
    private static LessonPack.Lesson lesson(String explanation) {
        var definition=new QuestionDefinition(QuestionType.SINGLE_CHOICE,new Prompt("Nghe và chọn.","Which animal?",null,List.of(new Part("a","Cat"),new Part("b","Dog")),List.of(),List.of(),List.of(),null),
                new Rules(List.of(),List.of("a"),List.of(),List.of(),null,false,true),explanation,"A cat.","A cat.");
        return new LessonPack.Lesson("test-pack",StudyArea.LISTENING,EnglishLevel.B1,"animals","Động vật",1,1,"Animals","Nghe tên con vật.",5,
                new Theory(null,null,null,List.of(new TheoryWord("cat",null,"mèo"))),List.of(new LessonPack.Source("AUDIO","clip-source","Clip","Test credit","https://example.com")),
                List.of(new LessonPack.Question("LISTENING_CHOICE","Which animal?","listening:test:1","Animals",definition,"clip.wav","Test credit",null,List.of())));
    }
    /** Long enough for every shadowing segment of the pack. */
    private static byte[] longWav() {
        int data=16000*2*120;var b=java.nio.ByteBuffer.allocate(44+data).order(java.nio.ByteOrder.LITTLE_ENDIAN);
        b.put(AdminAuthoringFlowIT.wav(),0,44).putInt(4,36+data).putInt(40,data);
        while(b.remaining()>0) { b.putShort((short)8000); }return b.array();
    }
}
