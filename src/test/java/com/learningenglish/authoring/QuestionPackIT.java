package com.learningenglish.authoring;

import java.nio.file.*;
import java.util.*;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.learningenglish.account.*;
import com.learningenglish.learning.*;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;
import static org.assertj.core.api.Assertions.*;

/** Validate actual exported content with the same constraints used by admin review. */
@SpringBootTest(properties={"app.shadowing.worker-enabled=false","app.telegram.worker-enabled=false","app.matches.scheduling-enabled=false"})
@ActiveProfiles("test") @Transactional
class QuestionPackIT {
    @Autowired ObjectMapper mapper;
    @Autowired AuthoringValidator authoring;
    @Autowired jakarta.validation.Validator beans;
    @Autowired QuestionGrader grader;
    @Autowired JdbcTemplate jdbc;
    @Autowired AccountService accounts;

    @Test void everyExportedQuestionCanBeReviewedAndGraded() throws Exception {
        Path root=Path.of("data/question-pack-b2-c1-800");
        org.junit.jupiter.api.Assumptions.assumeTrue(Files.isRegularFile(root.resolve("questions.json")),"Optional operator content pack is not part of the runtime Docker context");
        var admin=accounts.registerAdmin(new RegistrationRequest("pack-validation@example.com","test-pack-validation-123"));
        for(var audio:mapper.readTree(root.resolve("audio-manifest.json").toFile())) {
            UUID id=UUID.fromString(audio.path("id").asText());
            var path=root.resolve("audio").resolve(audio.path("key").asText()+".wav");
            assertThat(Files.size(path)).isGreaterThan(44);
            int duration=com.learningenglish.shadowing.WavAudio.duration(Files.readAllBytes(path),300,true);
            jdbc.update("INSERT INTO shadowing_media(id,content_type,size_bytes,duration_ms,sha256,created_at) VALUES (?,'audio/wav',?,?,?,CURRENT_TIMESTAMP)",id,Files.size(path),duration,"0".repeat(64));
            jdbc.update("INSERT INTO authoring_media(id,uploaded_by,title,source_credit,created_at) VALUES (?,?,?,'Test original synthetic audio',CURRENT_TIMESTAMP)",id,admin.id(),audio.path("key").asText());
        }
        var counts=new TreeMap<String,Integer>(); var ids=new HashSet<String>();
        for(var entry:mapper.readTree(root.resolve("questions.json").toFile())) {
            assertThat(ids.add(entry.path("id").asText())).isTrue();
            var input=mapper.treeToValue(entry.path("content"),AuthoringDtos.QuestionInput.class);
            assertThat(beans.validate(input)).as(entry.path("questionKey").asText()).isEmpty();
            authoring.validate(input);
            counts.merge(input.level()+"/"+input.area(),1,Integer::sum);
            for(var option:input.definition().prompt().options()) {
                var answer=new LearningDtos.Answer(option.id(),null,null,null,null,null);
                boolean expected=input.definition().rules().correctOptionIds().contains(option.id());
                assertThat(grader.grade(input.definition(),answer).correct()).isEqualTo(expected);
            }
            if(input.area()==StudyArea.LISTENING) { assertThat(input.definition().prompt().context()).isNull(); }
        }
        assertThat(ids).hasSize(800);
        assertThat(counts).hasSize(10);
        assertThat(counts.values()).allMatch(n->n==80);
    }
}
