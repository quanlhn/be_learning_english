package com.learningenglish.telegram;

import java.util.*;
import com.learningenglish.learning.*;
import com.learningenglish.account.*;
import org.junit.jupiter.api.Test;
import static org.assertj.core.api.Assertions.*;

class TelegramFormatTest {
    final TelegramFormat format=new TelegramFormat();
    QuestionBank.ReviewedQuestion q(QuestionDefinition d) { return new QuestionBank.ReviewedQuestion(UUID.randomUUID(),"k","Knowledge",StudyArea.GRAMMAR,EnglishLevel.B2,d); }
    @Test void singleChoiceMapsVisibleLettersWhileTextKeepsGradingNormalization() {
        assertThat(format.parse("B",List.of(q(LearningFixtures.choice()))).get(0).optionId()).isEqualTo("b");
        assertThat(format.parse("MAKE!",List.of(q(LearningFixtures.text()))).get(0).text()).isEqualTo("MAKE!");
    }
    @Test void testsRequireEveryNumberOnceAndAllowEqualsInText() {
        var questions=List.of(q(LearningFixtures.choice()),q(LearningFixtures.text()),q(LearningFixtures.text()));
        assertThat(format.parse("1=B\n2=make\n3=x=y",questions).get(2).text()).isEqualTo("x=y");
        assertThatThrownBy(()->format.parse("1=B\n2=make",questions)).hasMessageContaining("3");
        assertThatThrownBy(()->format.parse("1=B\n1=A\n3=make",questions)).hasMessageContaining("lặp");
        assertThatThrownBy(()->format.parse("B\nmake\nmake",questions)).hasMessageContaining("số=đáp án");
    }
    @Test void promptDoesNotLeakKeysExplanationTranscriptAndChunksPreserveUnicode() {
        String rendered=String.join("",format.questions(UUID.randomUUID(),List.of(q(LearningFixtures.listening()))));
        assertThat(rendered).contains("A: 8:50","Reply").doesNotContain("The new departure time is", "The departure has changed");
        String longText="🙂".repeat(4100);
        var chunks=format.chunks(longText);
        assertThat(chunks).hasSize(2);assertThat(String.join("",chunks)).isEqualTo(longText);
        assertThat(chunks).allMatch(s->s.codePointCount(0,s.length())<=3900);
    }
    @Test void tileCorrectionAndEvidenceSyntaxReuseTheReviewedGrader() {
        var p=LearningFixtures.prompt("Question",List.of(new QuestionDefinition.Part("yes","Yes"),new QuestionDefinition.Part("no","No")),
                List.of(new QuestionDefinition.Part("t1","a"),new QuestionDefinition.Part("t2","b")),List.of(new QuestionDefinition.Part("s1","Evidence")),List.of(new QuestionDefinition.Part("seg","bad")),null);
        var rules=new QuestionDefinition.Rules(List.of("ab","fixed"),List.of("yes"),List.of(List.of("t1","t2")),List.of("s1"),"seg",false,false);
        var grader=new QuestionGrader();
        for(var entry:Map.of(QuestionType.WORD_ASSEMBLY,"t1,t2",QuestionType.SENTENCE_ORDER,"t1,t2",QuestionType.ERROR_CORRECTION,"seg|fixed",QuestionType.READING_EVIDENCE,"A|s1").entrySet()) {
            var definition=new QuestionDefinition(entry.getKey(),p,rules,"Explanation","Example",null);
            var parsed=format.parse(entry.getValue(),List.of(q(definition))).get(0);
            assertThat(grader.grade(definition,parsed).correct()).isTrue();
        }
        assertThat(format.solution(LearningFixtures.choice())).isEqualTo("A (First choice)");
    }
}
