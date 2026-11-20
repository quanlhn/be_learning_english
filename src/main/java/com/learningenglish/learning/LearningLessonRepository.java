package com.learningenglish.learning;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import com.learningenglish.account.EnglishLevel;
import com.learningenglish.account.StudyArea;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface LearningLessonRepository extends JpaRepository<LearningLesson, UUID> {
    Optional<LearningLesson> findByIdAndPublishedTrue(UUID id);

    @Query("select l from LearningLesson l where l.published = true and l.area = :area and l.level = :level "
            + "and (:topic is null or l.topicKey = :topic) order by l.title, l.id")
    Page<LearningLesson> catalog(StudyArea area, EnglishLevel level, String topic, Pageable page);

    @Query("select distinct l.topicKey as key, l.topicTitle as title from LearningLesson l "
            + "where l.published = true and l.area = :area and l.level = :level order by l.topicKey")
    List<TopicProjection> topics(StudyArea area, EnglishLevel level);

    interface TopicProjection {
        String getKey();
        String getTitle();
    }
}
