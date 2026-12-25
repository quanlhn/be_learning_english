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

    /** One row per category and level. Lessons without a parent topic are their own topic. */
    @Query("select l.topicGroupTitle as groupTitle, coalesce(l.parentTopicKey, l.topicKey) as parentKey, coalesce(l.parentTopicTitle, l.topicTitle) as parentTitle, "
            + "l.topicKey as topicKey, l.topicTitle as topicTitle, l.level as level, count(l) as lessons, min(l.topicPosition) as position "
            + "from LearningLesson l where l.published = true and l.area = com.learningenglish.account.StudyArea.VOCABULARY "
            + "and (l.kind = :kind or (l.kind is null and :kind = com.learningenglish.learning.LessonKind.WORD)) "
            + "group by l.topicGroupTitle, coalesce(l.parentTopicKey, l.topicKey), coalesce(l.parentTopicTitle, l.topicTitle), l.topicKey, l.topicTitle, l.level "
            + "order by min(l.topicPosition), l.topicKey, l.level")
    List<VocabularyTopicCount> vocabularyTopics(LessonKind kind);

    @Query("select l.topicKey as topicKey, l.level as level, count(distinct l.id) as lessons from LearningLesson l, LearningAttempt a "
            + "where a.lessonId = l.id and l.published = true and l.area = com.learningenglish.account.StudyArea.VOCABULARY "
            + "and a.accountId = :owner and a.status = com.learningenglish.learning.AttemptStatus.COMPLETED group by l.topicKey, l.level")
    List<VocabularyDone> vocabularyCompleted(UUID owner);

    /**
     * accented and plain are the two arguments of TRANSLATE; empty when accents count. word finds the English words a generated lesson lists after
     * the colon of its objective. Lessons outside every topic share a topic when they share its title, as in vocabularyOutline.
     */
    @Query("select l from LearningLesson l where l.published = true and l.area = com.learningenglish.account.StudyArea.VOCABULARY "
            + "and (l.kind = :kind or (l.kind is null and :kind = com.learningenglish.learning.LessonKind.WORD)) and (:level is null or l.level = :level) "
            + "and (:topic is null or coalesce(l.parentTopicKey, l.topicKey) = :topic or (l.parentTopicKey is null and l.topicGroupTitle is null and l.topicTitle = "
            + "(select min(t.topicTitle) from LearningLesson t where t.published = true and t.topicKey = :topic and t.parentTopicKey is null and t.topicGroupTitle is null))) and (:category is null or l.topicKey = :category) "
            + "and (:text is null or cast(function('translate', lower(l.title), :accented, :plain) as String) like :text escape '!' or cast(function('translate', lower(l.topicTitle), :accented, :plain) as String) like :text escape '!' or cast(function('translate', lower(l.parentTopicTitle), :accented, :plain) as String) like :text escape '!' or lower(l.objective) like :word escape '!') "
            + "order by l.topicPosition, l.level, l.lessonPosition, l.title, l.id")
    Page<LearningLesson> vocabulary(LessonKind kind, EnglishLevel level, String topic, String category, String text, String word, String accented, String plain, Pageable page);

    interface VocabularyTopicCount {
        String getGroupTitle();
        String getParentKey();
        String getParentTitle();
        String getTopicKey();
        String getTopicTitle();
        EnglishLevel getLevel();
        long getLessons();
    }

    interface VocabularyDone {
        String getTopicKey();
        EnglishLevel getLevel();
        long getLessons();
    }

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
