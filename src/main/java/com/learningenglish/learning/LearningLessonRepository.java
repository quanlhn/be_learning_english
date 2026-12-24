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
            + "and (:topic is null or l.topicKey = :topic) order by l.topicPosition, l.lessonPosition, l.title, l.id")
    Page<LearningLesson> catalog(StudyArea area, EnglishLevel level, String topic, Pageable page);

    @Query("select l.topicKey as key, min(l.topicTitle) as title from LearningLesson l "
            + "where l.published = true and l.area = :area and l.level = :level "
            + "group by l.topicKey order by min(l.topicPosition), l.topicKey")
    List<TopicProjection> topics(StudyArea area, EnglishLevel level);

    /** Ordered course outline without question lists; one row per published lesson. */
    @Query("select l.id as id, l.title as title, l.topicKey as topicKey, l.topicTitle as topicTitle, l.area as area, l.level as level "
            + "from LearningLesson l where l.published = true and l.level = :level and l.area = :area "
            + "order by l.topicPosition, l.lessonPosition, l.title, l.id")
    List<OutlineProjection> outline(StudyArea area, EnglishLevel level);

    @Query("select l.area as area, l.level as level, count(l) as lessons from LearningLesson l "
            + "where l.published = true group by l.area, l.level")
    List<LevelCount> countPublished();

    @Query("select l.area as area, l.level as level, count(distinct l.id) as lessons from LearningLesson l, LearningAttempt a "
            + "where a.lessonId = l.id and l.published = true and a.accountId = :owner and a.status = :status "
            + "group by l.area, l.level")
    List<LevelCount> countAttempted(UUID owner, AttemptStatus status);

    interface LevelCount {
        StudyArea getArea();
        EnglishLevel getLevel();
        long getLessons();
    }

    interface OutlineProjection {
        UUID getId();
        String getTitle();
        String getTopicKey();
        String getTopicTitle();
        StudyArea getArea();
        EnglishLevel getLevel();
    }

    interface TopicProjection {
        String getKey();
        String getTitle();
    }
}
