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

    @Test void vocabularyLessonsAreFoundByKindTopicCategoryLevelAndText() throws Exception {
        UUID admin=account(true),learner=account(false);
        importer.importLesson(admin,vocabulary("v-birds-b1","birds","Chim",EnglishLevel.B1,LessonKind.WORD),directory);
        importer.importLesson(admin,vocabulary("v-birds-c1","birds","Chim",EnglishLevel.C1,LessonKind.WORD),directory);
        importer.importLesson(admin,vocabulary("v-fish-b1","fish","Cá 100%",EnglishLevel.B1,LessonKind.WORD),directory);
        importer.importLesson(admin,vocabulary("v-idiom-b1","idiom-luck","May mắn",EnglishLevel.B1,LessonKind.IDIOM),directory);
        old("VOCABULARY");
        var attempt=learning.start(learner,id("v-birds-b1"),UUID.randomUUID());
        learning.submit(learner,attempt.id(),1,new SubmitRequest(UUID.randomUUID(),new Answer(null,null,List.of("b","a"),null,null,null)));

        var all=learning.vocabularyOutline(learner,LessonKind.WORD,null);
        var animals=all.groups().stream().filter(group->group.title().equals("Thiên nhiên")).findFirst().orElseThrow().topics().get(0);
        assertThat(animals.key()).isEqualTo("animals");assertThat(animals.lessons()).isEqualTo(3);assertThat(animals.completedLessons()).isEqualTo(1);
        assertThat(animals.categories()).extracting(VocabularyCategory::key).containsExactlyInAnyOrder("birds","fish");
        // Lessons made before topics had parents stay reachable, in the untitled group.
        assertThat(all.groups()).filteredOn(group->group.title().isEmpty()).flatExtracting(VocabularyTopicGroup::topics).extracting(VocabularyTopic::key).contains("old");
        var c1=learning.vocabularyOutline(learner,LessonKind.WORD,EnglishLevel.C1);
        assertThat(c1.groups()).flatExtracting(VocabularyTopicGroup::topics).singleElement().satisfies(topic->{ assertThat(topic.lessons()).isEqualTo(1);assertThat(topic.completedLessons()).isZero(); });
        assertThat(c1.levels()).hasSizeGreaterThan(1);
        assertThat(learning.vocabularyOutline(learner,LessonKind.IDIOM,null).groups()).flatExtracting(VocabularyTopicGroup::topics).hasSize(1);

        assertThat(titles(learner,LessonKind.WORD,null,"animals",null,null)).containsExactlyInAnyOrder("v-birds-b1","v-birds-c1","v-fish-b1");
        assertThat(titles(learner,LessonKind.WORD,null,"animals","birds",null)).containsExactly("v-birds-b1","v-birds-c1");
        assertThat(titles(learner,LessonKind.WORD,EnglishLevel.C1,null,null,"CHIM")).containsExactly("v-birds-c1");
        assertThat(titles(learner,LessonKind.WORD,null,null,null,"100%")).containsExactly("v-fish-b1");
        assertThat(titles(learner,LessonKind.WORD,EnglishLevel.C1,null,null,"dong VAT")).isEqualTo(titles(learner,LessonKind.WORD,EnglishLevel.C1,null,null,"động vật")).isNotEmpty();
        assertThat(titles(learner,LessonKind.WORD,null,null,null,"%_%")).isEmpty();
        assertThat(titles(learner,LessonKind.WORD,null,"old",null,null)).containsExactly("Old");
        assertThat(titles(learner,LessonKind.IDIOM,null,null,null,null)).containsExactly("v-idiom-b1");
        // Generated lessons with one topic each and the same title are one topic to the learner.
        jdbc.update("UPDATE learning_lesson SET topic_key='old-2',title='Second' WHERE id=?",old("VOCABULARY"));
        assertThat(learning.vocabularyOutline(learner,LessonKind.WORD,null).groups()).filteredOn(group->group.title().isEmpty()).flatExtracting(VocabularyTopicGroup::topics).filteredOn(topic->topic.title().equals("Old"))
                .singleElement().satisfies(topic->{ assertThat(topic.key()).isEqualTo("old");assertThat(topic.lessons()).isEqualTo(2);assertThat(topic.categories()).hasSize(1); });
        assertThat(titles(learner,LessonKind.WORD,null,"old",null,null)).containsExactlyInAnyOrder("Old","Second");
        // The words after the colon of an objective are searched, from the start of a word.
        jdbc.update("UPDATE learning_lesson SET objective='Học 3 từ: heavy rain, storm, thunder.' WHERE id=?",id("v-fish-b1"));
        assertThat(titles(learner,LessonKind.WORD,null,null,null,"Rain")).containsExactly("v-fish-b1");
        assertThat(titles(learner,LessonKind.WORD,null,null,null,"ain")).isEmpty();assertThat(titles(learner,LessonKind.WORD,null,null,null,"học 3")).isEmpty();
        var first=learning.vocabularyLessons(learner,LessonKind.WORD,null,"animals",null,null,0,2);
        assertThat(first.items()).hasSize(2);assertThat(first.totalElements()).isEqualTo(3);assertThat(first.totalPages()).isEqualTo(2);
        assertThat(first.items().get(0).status()).isEqualTo("COMPLETED");
    }

    @Test void rebuiltPackHidesOnlyItsOwnMissingLessonsAndTheyCanComeBack() throws Exception {
        UUID admin=account(true);
        for(String key:List.of("word-v3-kept","word-v3-gone","word-v2-other")) { importer.importLesson(admin,vocabulary(key,key,key,EnglishLevel.B1,LessonKind.WORD),directory); }
        assertThat(importer.hideMissingLessons(Set.of("word-v3-kept"))).isEqualTo(1);
        assertThat(published(id("word-v3-gone"))).isFalse();assertThat(published(id("word-v3-kept"))).isTrue();assertThat(published(id("word-v2-other"))).isTrue();
        assertThat(retired("word-v3-gone")).isTrue();assertThat(retired("word-v3-kept")).isFalse();
        importer.importLesson(admin,vocabulary("word-v3-gone","word-v3-gone","word-v3-gone",EnglishLevel.B1,LessonKind.WORD),directory);
        assertThat(published(id("word-v3-gone"))).isTrue();
    }
    private boolean retired(String key) {
        return jdbc.queryForObject("SELECT v.retired FROM learning_question_version v JOIN learning_lesson_question q ON q.question_version_id=v.id JOIN learning_lesson l ON l.id=q.lesson_id WHERE l.lesson_key=?",Boolean.class,key);
    }

    @Test void packWithoutTheNewFieldsKeepsItsStoredForm() throws Exception {
        assertThat(mapper.writeValueAsString(lesson("An explanation that is long enough."))).doesNotContain("\"kind\":null","parentTopic","topicGroup","partOfSpeech");
    }

    private List<String> titles(UUID learner,LessonKind kind,EnglishLevel level,String topic,String category,String text) {
        return learning.vocabularyLessons(learner,kind,level,topic,category,text,0,20).items().stream().map(LessonSummary::title).toList();
    }
    private UUID id(String key) { return jdbc.queryForObject("SELECT id FROM learning_lesson WHERE lesson_key=?",UUID.class,key); }
    private static LessonPack.Lesson vocabulary(String key,String category,String title,EnglishLevel level,LessonKind kind) {
        var definition=new QuestionDefinition(QuestionType.MATCHING,new Prompt("Nối từ với nghĩa.","Nối 2 từ với nghĩa.",null,List.of(new Part("a","con mèo"),new Part("b","con chó")),List.of(new Part("1","dog"),new Part("2","cat")),List.of(),List.of(),null),
                new Rules(List.of(),List.of(),List.of(List.of("b","a")),List.of(),null,false,false),"dog là con chó, cat là con mèo.",null,null);
        return new LessonPack.Lesson(key,StudyArea.VOCABULARY,level,category,title,1,1,key,"Nắm hai từ.",5,null,List.of(new LessonPack.Source("TEXT",key,"Test","Test credit",null)),
                List.of(new LessonPack.Question("VOCAB_MATCHING","Nối từ","vocab:"+key,title,definition,null,null,null,List.of())),kind,kind==LessonKind.WORD?"animals":"idioms","Động vật","Thiên nhiên");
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
                List.of(new LessonPack.Question("LISTENING_CHOICE","Which animal?","listening:test:1","Animals",definition,"clip.wav","Test credit",null,List.of())),null,null,null,null);
    }
    /** Long enough for every shadowing segment of the pack. */
    private static byte[] longWav() {
        int data=16000*2*120;var b=java.nio.ByteBuffer.allocate(44+data).order(java.nio.ByteOrder.LITTLE_ENDIAN);
        b.put(AdminAuthoringFlowIT.wav(),0,44).putInt(4,36+data).putInt(40,data);
        while(b.remaining()>0) { b.putShort((short)8000); }return b.array();
    }
}
