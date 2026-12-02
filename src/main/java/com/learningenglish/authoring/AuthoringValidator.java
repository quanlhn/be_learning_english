package com.learningenglish.authoring;

import java.util.*;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.learningenglish.account.*;
import com.learningenglish.learning.*;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;
import static com.learningenglish.authoring.AuthoringProblem.require;

@Component
public class AuthoringValidator {
    private final QuestionTemplates templates;
    private final QuestionCodec codec;
    private final ObjectMapper mapper;
    private final JdbcTemplate jdbc;
    public AuthoringValidator(QuestionTemplates templates,QuestionCodec codec,ObjectMapper mapper,JdbcTemplate jdbc) { this.templates=templates;this.codec=codec;this.mapper=mapper;this.jdbc=jdbc; }
    public void validateDraft(AuthoringDtos.QuestionInput input) {
        require(input!=null && input.definition()!=null && input.definition().prompt()!=null,"Select a template and provide draft content.");
        var template=templates.find(input.templateKey());
        require(template.area()==input.area() && template.type()==input.definition().type(),"The selected template does not match the skill or question type.");
        require(input.knowledgeKey()!=null && input.knowledgeKey().matches("[A-Za-z0-9:_-]{1,120}"),"Use a valid knowledge key.");
        try { require(mapper.writeValueAsString(input).length()<=65536,"Draft content is too large."); }
        catch(java.io.IOException failure) { throw AuthoringProblem.invalid("Invalid draft content."); }
        if(input.mediaId()!=null) { require(jdbc.queryForObject("SELECT COUNT(*) FROM authoring_media WHERE id=?",Integer.class,input.mediaId())==1,"Model audio is unavailable."); }
    }
    public void validate(AuthoringDtos.QuestionInput input) {
        validateDraft(input);
        require(input!=null && input.definition()!=null,"Question content is required.");
        var template=templates.find(input.templateKey());var d=input.definition();var p=d.prompt();
        require(template.area()==input.area() && template.type()==d.type(),"The selected template does not match the skill or question type.");
        require(input.knowledgeKey()!=null && input.knowledgeKey().matches("[A-Za-z0-9:_-]{1,120}"),"Use a stable knowledge key with letters, digits, dash, underscore or colon.");
        try {
            String json=mapper.writeValueAsString(d);require(json.length()<=65536,"Question content is too large.");
            codec.question(new QuestionVersion("validation",1,input.area(),input.level(),input.knowledgeKey(),input.knowledgeTitle(),true,json));
        } catch(LearningProblem|java.io.IOException|NullPointerException failure) { throw AuthoringProblem.invalid("Complete the question, answer key, explanation and media required by its template."); }
        for(var parts:List.of(p.options(),p.tiles(),p.sentences(),p.errorSegments())) {
            require(parts.stream().allMatch(part->part.text().length()<=4000),"A question part exceeds 4000 characters.");
        }
        if(d.type()==QuestionType.SINGLE_CHOICE || d.type()==QuestionType.READING_EVIDENCE) {
            require(p.options().size()>=2 && p.options().size()<=8 && d.rules().correctOptionIds().size()==1,"Provide 2–8 options and one correct option.");
            require(p.options().stream().map(part->part.text().strip().toLowerCase(Locale.ROOT)).distinct().count()==p.options().size(),"Options must have different text.");
        }
        if(d.rules()!=null) { require(d.rules().acceptedText().size()<=20 && d.rules().acceptedOrders().size()<=20,"Use at most 20 accepted answers or orders."); }
        if(input.area()==StudyArea.READING) { require(p.context()!=null && !p.context().isBlank(),"Provide the reading passage."); }
        if(d.type()==QuestionType.WORD_ASSEMBLY) {
            require(p.tiles().stream().allMatch(part->part.text().length()==1),"Word assembly uses one character per tile.");
            String available=p.tiles().stream().map(QuestionDefinition.Part::text).reduce("",String::concat).toLowerCase(Locale.ROOT);
            var letters=available.chars().sorted().toArray();
            require(d.rules().acceptedText().stream().allMatch(word->Arrays.equals(letters,word.strip().toLowerCase(Locale.ROOT).chars().sorted().toArray())),"Every accepted word must use exactly the available letters.");
        }
        if(input.vocabularySenseId()!=null) { require(jdbc.queryForObject("SELECT COUNT(*) FROM vocabulary_sense WHERE id=?",Integer.class,input.vocabularySenseId())==1,"The selected vocabulary sense no longer exists."); }
        boolean needsAudio=input.area()==StudyArea.LISTENING || input.area()==StudyArea.PRONUNCIATION;
        if(needsAudio || input.mediaId()!=null) {
            require(input.mediaId()!=null,"Upload and select model audio.");
            var duration=jdbc.query("SELECT m.duration_ms FROM authoring_media a JOIN shadowing_media m ON m.id=a.id WHERE a.id=? AND m.deleted_at IS NULL",(rs,n)->rs.getInt(1),input.mediaId());
            require(!duration.isEmpty(),"Model audio is unavailable.");
            require(("/api/learning/media/"+input.mediaId()).equals(p.audioUrl()),"The audio URL must match the selected uploaded asset.");
            if(d.type()==QuestionType.SELF_RECORDING) {
                require(input.locale()!=null && Set.of("en-US","en-GB").contains(input.locale()),"Choose en-US or en-GB.");
                require(!input.segments().isEmpty(),"Add at least one shadowing segment.");int end=0;
                for(var segment:input.segments()) {
                    require(segment.startMs()>=end && segment.endMs()>segment.startMs() && segment.endMs()<=duration.get(0)
                            && segment.endMs()-segment.startMs()<=20000 && segment.text()!=null && !segment.text().isBlank(),"Shadowing segments must be ordered, within the audio, and at most 20 seconds each.");end=segment.endMs();
                }
            }
        } else { require(p.audioUrl()==null || p.audioUrl().isBlank(),"Select an uploaded audio asset instead of an arbitrary URL."); }
        if(d.type()!=QuestionType.SELF_RECORDING) { require(input.segments().isEmpty(),"Segments apply only to shadowing."); }
    }
}
