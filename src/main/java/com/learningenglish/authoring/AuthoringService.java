package com.learningenglish.authoring;

import java.sql.*;
import java.time.Instant;
import java.util.*;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.learningenglish.account.*;
import com.learningenglish.learning.*;
import com.learningenglish.shadowing.ShadowingMediaAuthoringService;
import com.learningenglish.shared.error.ResourceNotFoundException;
import com.learningenglish.authoring.AuthoringDtos.*;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import static com.learningenglish.authoring.AuthoringProblem.require;

@Service @Transactional(readOnly=true)
public class AuthoringService {
    private final JdbcTemplate jdbc;
    private final ObjectMapper mapper;
    private final AccountService accounts;
    private final AuthoringValidator validator;
    private final AdminContentPublisher publisher;
    private final ShadowingMediaAuthoringService media;
    private final QuestionGrader grader;
    public AuthoringService(JdbcTemplate jdbc,ObjectMapper mapper,AccountService accounts,AuthoringValidator validator,
            AdminContentPublisher publisher,ShadowingMediaAuthoringService media,QuestionGrader grader) {
        this.jdbc=jdbc;this.mapper=mapper;this.accounts=accounts;this.validator=validator;this.publisher=publisher;this.media=media;this.grader=grader;
    }
    public DraftPage questions(UUID actor,StudyArea area,EnglishLevel level,Status status,String query,int page,int size) {
        accounts.requireAdmin(actor);var args=new ArrayList<Object>();String where=questionFilter(area,level,status,query,args);
        long count=jdbc.queryForObject("SELECT COUNT(*) FROM authoring_question"+where,Long.class,args.toArray());args.add(size);args.add((long)page*size);
        return new DraftPage(jdbc.query("SELECT * FROM authoring_question"+where+" ORDER BY updated_at DESC,id LIMIT ? OFFSET ?",this::mapDraft,args.toArray()),page,size,count);
    }
    public Draft question(UUID actor,UUID id) { accounts.requireAdmin(actor);return draft(id,false); }
    public List<Event> events(UUID actor,UUID id) {
        accounts.requireAdmin(actor);draft(id,false);
        return jdbc.query("SELECT * FROM authoring_event WHERE draft_id=? ORDER BY created_at,id",(rs,n)->new Event(rs.getObject("id",UUID.class),rs.getObject("actor_id",UUID.class),rs.getString("action"),rs.getInt("version"),rs.getString("note"),rs.getTimestamp("created_at").toInstant()),id);
    }
    @Transactional public Draft create(UUID actor,QuestionInput input) {
        write(actor);validator.validateDraft(input);return insert(actor,input,"admin:"+UUID.randomUUID(),true);
    }
    private Draft insert(UUID actor,QuestionInput input,String key,boolean family) {
        UUID id=UUID.randomUUID();if(family) { jdbc.update("INSERT INTO authoring_question_family(question_key) VALUES (?)",key); }
        jdbc.update("INSERT INTO authoring_question(id,question_key,area,english_level,template_key,title,status,version,body_json,created_by,updated_by,created_at,updated_at) VALUES (?,?,?,?,?,?,'DRAFT',0,?,?,?,CURRENT_TIMESTAMP,CURRENT_TIMESTAMP)",
                id,key,input.area().name(),input.level().name(),input.templateKey(),input.title(),json(input),actor,actor);
        event(id,actor,"CREATED",0,null);return draft(id,false);
    }
    @Transactional public Draft update(UUID actor,UUID id,SaveQuestion request) {
        write(actor);Draft before=draft(id,true);editable(before,request.version());validator.validateDraft(request.content());
        var input=request.content();
        jdbc.update("UPDATE authoring_question SET area=?,english_level=?,template_key=?,title=?,body_json=?,status='DRAFT',version=version+1,updated_by=?,updated_at=CURRENT_TIMESTAMP WHERE id=?",
                input.area().name(),input.level().name(),input.templateKey(),input.title(),json(input),actor,id);
        event(id,actor,"EDITED",request.version()+1,null);return draft(id,false);
    }
    @Transactional public Draft submit(UUID actor,UUID id,Review request) {
        write(actor);var before=draft(id,true);
        if(before.status()==Status.PENDING_REVIEW && before.version()==request.version()+1) { return before; }
        editable(before,request.version());validator.validate(before.content());
        jdbc.update("UPDATE authoring_question SET status='PENDING_REVIEW',version=version+1,updated_by=?,updated_at=CURRENT_TIMESTAMP,review_note=NULL,reviewed_by=NULL,reviewed_at=NULL WHERE id=?",actor,id);
        event(id,actor,"SUBMITTED",request.version()+1,null);return draft(id,false);
    }
    @Transactional public Draft approve(UUID actor,UUID id,Review request) {
        write(actor);var initial=draft(id,false);
        jdbc.queryForObject("SELECT question_key FROM authoring_question_family WHERE question_key=? FOR UPDATE",String.class,initial.questionKey());
        var before=draft(id,true);
        if(before.status()==Status.APPROVED && before.version()==request.version()+1) { return before; }
        if(before.status()!=Status.PENDING_REVIEW || before.version()!=request.version()) { throw AuthoringProblem.conflict(); }
        var input=before.content();validator.validate(input);UUID version=UUID.randomUUID();var definition=input.definition();
        if(definition.type()==QuestionType.SELF_RECORDING) {
            var p=definition.prompt();var prompt=new QuestionDefinition.Prompt(p.instruction(),p.text(),p.context(),p.options(),p.tiles(),p.sentences(),p.errorSegments(),"/api/shadowing/exercises/"+version+"/audio");
            definition=new QuestionDefinition(definition.type(),prompt,definition.rules(),definition.explanation(),definition.example(),definition.transcript(),definition.hint());
        }
        publisher.question(version,before.questionKey(),input.area(),input.level(),input.knowledgeKey(),input.knowledgeTitle(),definition);
        if(definition.type()==QuestionType.SELF_RECORDING) {
            var asset=mediaInfo(input.mediaId());
            media.publish(version,input.mediaId(),input.locale(),input.segments().stream().map(Segment::text).reduce((a,b)->a+" "+b).orElseThrow(),asset.sourceCredit(),hash(json(input)),
                    input.segments().stream().map(s->new ShadowingMediaAuthoringService.Segment(s.startMs(),s.endMs(),s.text(),s.focusNote())).toList());
        }
        jdbc.update("UPDATE authoring_question SET status='APPROVED',published_version_id=?,version=version+1,review_note=?,reviewed_by=?,reviewed_at=CURRENT_TIMESTAMP,updated_by=?,updated_at=CURRENT_TIMESTAMP WHERE id=?",version,request.note(),actor,actor,id);
        event(id,actor,"APPROVED",request.version()+1,request.note());return draft(id,false);
    }
    @Transactional public Draft reject(UUID actor,UUID id,Review request) {
        write(actor);require(request.note()!=null && !request.note().isBlank(),"Explain why the question needs changes.");var before=draft(id,true);
        if(before.status()!=Status.PENDING_REVIEW || before.version()!=request.version()) { throw AuthoringProblem.conflict(); }
        jdbc.update("UPDATE authoring_question SET status='REJECTED',version=version+1,review_note=?,reviewed_by=?,reviewed_at=CURRENT_TIMESTAMP,updated_by=?,updated_at=CURRENT_TIMESTAMP WHERE id=?",request.note(),actor,actor,id);
        event(id,actor,"REJECTED",request.version()+1,request.note());return draft(id,false);
    }
    @Transactional public Draft copy(UUID actor,UUID id,boolean revision) {
        write(actor);var before=draft(id,false);
        if(!revision) { return insert(actor,before.content(),"admin:"+UUID.randomUUID(),true); }
        require(before.status()==Status.APPROVED,"Create a revision from an approved question.");
        jdbc.queryForObject("SELECT question_key FROM authoring_question_family WHERE question_key=? FOR UPDATE",String.class,before.questionKey());
        var open=jdbc.query("SELECT * FROM authoring_question WHERE question_key=? AND status<>'APPROVED' ORDER BY created_at LIMIT 1",this::mapDraft,before.questionKey());
        return open.isEmpty()?insert(actor,before.content(),before.questionKey(),false):open.get(0);
    }
    /** Trusted import: reuses an identical approved question, otherwise creates and approves the next version. */
    @Transactional public Draft importApproved(UUID actor,String key,QuestionInput input) {
        write(actor);validator.validate(input);
        var latest=jdbc.query("SELECT * FROM authoring_question WHERE question_key=? AND status='APPROVED' ORDER BY reviewed_at DESC,id LIMIT 1",this::mapDraft,key);
        if(!latest.isEmpty() && json(latest.get(0).content()).equals(json(input))) { return latest.get(0); }
        boolean family=jdbc.queryForObject("SELECT COUNT(*) FROM authoring_question_family WHERE question_key=?",Integer.class,key)==0;
        var draft=insert(actor,input,key,family);var pending=submit(actor,draft.id(),new Review(draft.version(),null));
        var approved=approve(actor,draft.id(),new Review(pending.version(),"Imported lesson pack"));
        jdbc.update("UPDATE learning_question_version SET retired=TRUE WHERE question_key=? AND id<>?",key,approved.publishedVersionId());
        return approved;
    }
    @Transactional public Media importMedia(UUID actor,UUID id,String title,String credit,byte[] wav) {
        write(actor);media.storeOnce(id,wav);
        if(jdbc.queryForObject("SELECT COUNT(*) FROM authoring_media WHERE id=?",Integer.class,id)==0) {
            jdbc.update("INSERT INTO authoring_media(id,uploaded_by,title,source_credit,created_at) VALUES (?,?,?,?,CURRENT_TIMESTAMP)",id,actor,title,credit);
        }
        return mediaInfo(id);
    }
    /** Keeps the published lesson ID across imports, so attempts, notes and links stay valid. */
    @Transactional public UUID importLesson(UUID actor,AdminContentPublisher.PackLesson lesson,List<Draft> questions) {
        write(actor);var input=new LessonInput(lesson.title(),lesson.objective(),lesson.area(),lesson.level(),lesson.topicKey(),lesson.topicTitle(),questions.stream().map(Draft::id).toList());
        validateLesson(input);UUID published=publisher.packLesson(lesson,questions.stream().map(Draft::publishedVersionId).toList());
        questions.stream().map(q->q.content().mediaId()).filter(Objects::nonNull).distinct().forEach(id->jdbc.update("UPDATE authoring_media SET published=TRUE WHERE id=?",id));
        if(jdbc.update("UPDATE authoring_lesson SET title=?,body_json=?,version=version+1,updated_by=?,updated_at=CURRENT_TIMESTAMP WHERE published_lesson_id=?",input.title(),json(input),actor,published)==0) {
            jdbc.update("INSERT INTO authoring_lesson(id,title,area,english_level,body_json,status,created_by,updated_by,published_lesson_id,created_at,updated_at) VALUES (?,?,?,?,?,'PUBLISHED',?,?,?,CURRENT_TIMESTAMP,CURRENT_TIMESTAMP)",
                    UUID.randomUUID(),input.title(),input.area().name(),input.level().name(),json(input),actor,actor,published);
        }
        return published;
    }
    public List<UUID> questionIds(UUID actor,StudyArea area,EnglishLevel level,Status status,String query) {
        accounts.requireAdmin(actor);var args=new ArrayList<Object>();String where=questionFilter(area,level,status,query,args);
        return jdbc.query("SELECT id FROM authoring_question"+where+" ORDER BY updated_at DESC,id LIMIT 2000",(rs,n)->rs.getObject(1,UUID.class),args.toArray());
    }
    public List<UUID> lessonIds(UUID actor,StudyArea area,EnglishLevel level,String status) {
        accounts.requireAdmin(actor);var args=new ArrayList<Object>();String where=lessonFilter(area,level,status,args);
        return jdbc.query("SELECT id FROM authoring_lesson"+where+" ORDER BY updated_at DESC,id LIMIT 2000",(rs,n)->rs.getObject(1,UUID.class),args.toArray());
    }
    public SourcePage sources(UUID actor,String kind,String query,int page,int size) {
        accounts.requireAdmin(actor);var args=new ArrayList<Object>();String where=" WHERE 1=1";
        if(kind!=null) { where+=" AND s.source_kind=?";args.add(kind); }
        if(query!=null && !query.isBlank()) { where+=" AND (LOWER(s.title) LIKE ? ESCAPE '!' OR LOWER(s.source_key) LIKE ? ESCAPE '!')";args.add(like(query));args.add(like(query)); }
        long count=jdbc.queryForObject("SELECT COUNT(*) FROM learning_content_source s"+where,Long.class,args.toArray());args.add(size);args.add((long)page*size);
        return new SourcePage(jdbc.query("SELECT s.*,l.title AS lesson_title,l.area,l.english_level FROM learning_content_source s JOIN learning_lesson l ON l.id=s.lesson_id"+where+" ORDER BY s.used_at DESC,s.source_kind,s.source_key,s.lesson_id LIMIT ? OFFSET ?",
                (rs,n)->new UsedSource(rs.getString("source_kind"),rs.getString("source_key"),rs.getString("title"),rs.getString("credit"),rs.getString("source_url"),
                        rs.getObject("lesson_id",UUID.class),rs.getString("lesson_title"),StudyArea.valueOf(rs.getString("area")),EnglishLevel.valueOf(rs.getString("english_level")),rs.getTimestamp("used_at").toInstant()),args.toArray()),page,size,count);
    }
    private String questionFilter(StudyArea area,EnglishLevel level,Status status,String query,List<Object> args) {
        String where=" WHERE 1=1";
        if(area!=null) { where+=" AND area=?";args.add(area.name()); }
        if(level!=null) { where+=" AND english_level=?";args.add(level.name()); }
        if(status!=null) { where+=" AND status=?";args.add(status.name()); }
        if(query!=null && !query.isBlank()) { where+=" AND LOWER(title) LIKE ? ESCAPE '!'";args.add(like(query)); }
        return where;
    }
    private String lessonFilter(StudyArea area,EnglishLevel level,String status,List<Object> args) {
        String where=" WHERE 1=1";
        if(area!=null) { where+=" AND area=?";args.add(area.name()); }
        if(level!=null) { where+=" AND english_level=?";args.add(level.name()); }
        if(status!=null) { where+=" AND status=?";args.add(status); }
        return where;
    }
    public Preview preview(UUID actor,PreviewRequest request) {
        accounts.requireAdmin(actor);validator.validate(request.content());return new Preview(request.content().definition(),request.answer()==null?null:grader.grade(request.content().definition(),request.answer()));
    }
    @Transactional public Media upload(UUID actor,String title,String credit,byte[] wav) {
        write(actor);require(title!=null && !title.isBlank() && title.length()<=160 && credit!=null && !credit.isBlank() && credit.length()<=2000,"Provide an audio title and source/permission credit.");
        var saved=media.store(wav);jdbc.update("INSERT INTO authoring_media(id,uploaded_by,title,source_credit,created_at) VALUES (?,?,?,?,CURRENT_TIMESTAMP)",saved.id(),actor,title,credit);
        return new Media(saved.id(),title,credit,saved.durationMs(),saved.sizeBytes());
    }
    public Media media(UUID actor,UUID id) { accounts.requireAdmin(actor);return mediaInfo(id); }
    public byte[] adminAudio(UUID actor,UUID id) { accounts.requireAdmin(actor);mediaInfo(id);return media.bytes(id); }
    public byte[] publishedAudio(UUID id) {
        if(jdbc.queryForObject("SELECT COUNT(*) FROM authoring_media WHERE id=? AND published=TRUE",Integer.class,id)!=1) { throw missing(); }
        return media.bytes(id);
    }
    private Media mediaInfo(UUID id) {
        return jdbc.query("SELECT a.*,m.duration_ms,m.size_bytes FROM authoring_media a JOIN shadowing_media m ON m.id=a.id WHERE a.id=? AND m.deleted_at IS NULL",(rs,n)->new Media(id,rs.getString("title"),rs.getString("source_credit"),rs.getInt("duration_ms"),rs.getInt("size_bytes")),id).stream().findFirst().orElseThrow(this::missing);
    }
    public LessonPage lessons(UUID actor,StudyArea area,EnglishLevel level,String status,int page,int size) {
        accounts.requireAdmin(actor);var args=new ArrayList<Object>();String where=lessonFilter(area,level,status,args);
        long count=jdbc.queryForObject("SELECT COUNT(*) FROM authoring_lesson"+where,Long.class,args.toArray());args.add(size);args.add((long)page*size);
        return new LessonPage(jdbc.query("SELECT * FROM authoring_lesson"+where+" ORDER BY updated_at DESC,id LIMIT ? OFFSET ?",this::mapLesson,args.toArray()),page,size,count);
    }
    public Lesson lesson(UUID actor,UUID id) { accounts.requireAdmin(actor);return lesson(id,false); }
    @Transactional public Lesson saveLesson(UUID actor,UUID id,SaveLesson request) {
        write(actor);validateLesson(request.content());
        if(id==null) {
            id=UUID.randomUUID();var c=request.content();
            jdbc.update("INSERT INTO authoring_lesson(id,title,area,english_level,body_json,status,created_by,updated_by,created_at,updated_at) VALUES (?,?,?,?,?,'DRAFT',?,?,CURRENT_TIMESTAMP,CURRENT_TIMESTAMP)",id,c.title(),c.area().name(),c.level().name(),json(c),actor,actor);
        } else {
            var old=lesson(id,true);if(!old.status().equals("DRAFT") || old.version()!=request.version()) { throw AuthoringProblem.conflict(); }
            var c=request.content();jdbc.update("UPDATE authoring_lesson SET title=?,area=?,english_level=?,body_json=?,version=version+1,updated_by=?,updated_at=CURRENT_TIMESTAMP WHERE id=?",c.title(),c.area().name(),c.level().name(),json(c),actor,id);
        } return lesson(id,false);
    }
    @Transactional public Lesson publishLesson(UUID actor,UUID id,Review request) {
        write(actor);var old=lesson(id,true);if(old.status().equals("PUBLISHED") && old.version()==request.version()+1) { return old; }
        if(!old.status().equals("DRAFT") || old.version()!=request.version()) { throw AuthoringProblem.conflict(); }
        var c=old.content();validateLesson(c);var drafts=c.questionIds().stream().map(q->draft(q,false)).toList();
        UUID published=publisher.lesson(c.title(),c.objective(),c.area(),c.level(),c.topicKey(),c.topicTitle(),drafts.stream().map(Draft::publishedVersionId).toList());
        drafts.stream().map(q->q.content().mediaId()).filter(Objects::nonNull).distinct().sorted(Comparator.comparing(UUID::toString))
                .forEach(mediaId->jdbc.update("UPDATE authoring_media SET published=TRUE WHERE id=?",mediaId));
        jdbc.update("UPDATE authoring_lesson SET status='PUBLISHED',version=version+1,published_lesson_id=?,updated_by=?,updated_at=CURRENT_TIMESTAMP WHERE id=?",published,actor,id);
        return lesson(id,false);
    }
    private void validateLesson(LessonInput input) {
        require(!input.questionIds().isEmpty() && input.questionIds().size()<=50 && new HashSet<>(input.questionIds()).size()==input.questionIds().size(),"Select 1–50 distinct approved questions.");
        for(var id:input.questionIds()) { var q=draft(id,false);require(q.status()==Status.APPROVED && q.content().area()==input.area() && q.content().level()==input.level(),"All lesson questions must be approved and have the same skill and level."); }
    }
    private void write(UUID actor) { accounts.lockProfileForLearningWrite(actor);accounts.requireAdmin(actor); }
    private Draft draft(UUID id,boolean lock) { return jdbc.query("SELECT * FROM authoring_question WHERE id=?"+(lock?" FOR UPDATE":""),this::mapDraft,id).stream().findFirst().orElseThrow(this::missing); }
    private Draft mapDraft(ResultSet rs,int row) throws SQLException {
        return new Draft(rs.getObject("id",UUID.class),rs.getString("question_key"),Status.valueOf(rs.getString("status")),rs.getInt("version"),read(rs.getString("body_json"),QuestionInput.class),rs.getObject("created_by",UUID.class),rs.getObject("updated_by",UUID.class),rs.getTimestamp("created_at").toInstant(),rs.getTimestamp("updated_at").toInstant(),rs.getString("review_note"),rs.getObject("reviewed_by",UUID.class),rs.getTimestamp("reviewed_at")==null?null:rs.getTimestamp("reviewed_at").toInstant(),rs.getObject("published_version_id",UUID.class));
    }
    private Lesson lesson(UUID id,boolean lock) { return jdbc.query("SELECT * FROM authoring_lesson WHERE id=?"+(lock?" FOR UPDATE":""),this::mapLesson,id).stream().findFirst().orElseThrow(this::missing); }
    private Lesson mapLesson(ResultSet rs,int row) throws SQLException { return new Lesson(rs.getObject("id",UUID.class),rs.getInt("version"),rs.getString("status"),read(rs.getString("body_json"),LessonInput.class),rs.getObject("published_lesson_id",UUID.class),rs.getTimestamp("updated_at").toInstant()); }
    private void editable(Draft draft,int version) { if(draft.version()!=version || !(draft.status()==Status.DRAFT || draft.status()==Status.REJECTED)) { throw AuthoringProblem.conflict(); } }
    private void event(UUID draft,UUID actor,String action,int version,String note) { jdbc.update("INSERT INTO authoring_event(id,draft_id,actor_id,action,version,note,created_at) VALUES (?,?,?,?,?,?,CURRENT_TIMESTAMP)",UUID.randomUUID(),draft,actor,action,version,note); }
    private String json(Object value) { try { return mapper.writeValueAsString(value); } catch(java.io.IOException failure) { throw AuthoringProblem.invalid("Invalid content."); } }
    private <T> T read(String json,Class<T> type) { try { return mapper.readValue(json,type); } catch(java.io.IOException failure) { throw new IllegalStateException("Invalid stored authoring content."); } }
    private ResourceNotFoundException missing() { return new ResourceNotFoundException("Authoring resource was not found."); }
    private String like(String query) { return "%"+query.strip().toLowerCase(Locale.ROOT).replace("!","!!").replace("%","!%").replace("_","!_")+"%"; }
    private String hash(String value) { return com.learningenglish.account.security.AccessTokenService.hash(value); }
}
