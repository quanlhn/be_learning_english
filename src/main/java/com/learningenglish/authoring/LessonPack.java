package com.learningenglish.authoring;

import java.util.List;
import com.fasterxml.jackson.annotation.JsonInclude;
import com.learningenglish.account.EnglishLevel;
import com.learningenglish.account.StudyArea;
import com.learningenglish.learning.LearningDtos.Theory;
import com.learningenglish.learning.LessonKind;
import com.learningenglish.learning.QuestionDefinition;

/** File format of data/lesson-pack-*; audio names are relative to the pack's audio directory. */
public record LessonPack(List<Lesson> lessons) {
    public record Source(String kind,String key,String title,String credit,String url) { }
    public record Question(String templateKey,String title,String knowledgeKey,String knowledgeTitle,QuestionDefinition definition,
            String audio,String audioCredit,String locale,List<AuthoringDtos.Segment> segments) { }
    public record Lesson(String key,StudyArea area,EnglishLevel level,String topicKey,String topicTitle,int topicPosition,int lessonPosition,
            String title,String objective,Integer estimatedMinutes,Theory theory,List<Source> sources,List<Question> questions,
            // Absent in older packs and left out of their content hash, so importing them again changes nothing.
            @JsonInclude(JsonInclude.Include.NON_NULL) LessonKind kind,
            @JsonInclude(JsonInclude.Include.NON_NULL) String parentTopicKey,@JsonInclude(JsonInclude.Include.NON_NULL) String parentTopicTitle,
            @JsonInclude(JsonInclude.Include.NON_NULL) String topicGroupTitle) { }
}
