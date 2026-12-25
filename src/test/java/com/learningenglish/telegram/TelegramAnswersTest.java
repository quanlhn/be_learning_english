package com.learningenglish.telegram;

import java.util.*;
import com.learningenglish.account.*;
import com.learningenglish.learning.*;
import com.learningenglish.learning.LearningDtos.Answer;
import com.learningenglish.learning.QuestionDefinition.*;
import org.junit.jupiter.api.Test;
import static org.assertj.core.api.Assertions.*;

class TelegramAnswersTest {
    final TelegramAnswers answers=new TelegramAnswers();
    final QuestionGrader grader=new QuestionGrader();
    static QuestionBank.ReviewedQuestion q(QuestionDefinition d) { return new QuestionBank.ReviewedQuestion(UUID.randomUUID(),"k","Knowledge",StudyArea.GRAMMAR,EnglishLevel.B2,d); }
    static List<Part> parts(String... texts) { List<Part> result=new ArrayList<>();for(int i=0;i<texts.length;i+=2) { result.add(new Part(texts[i],texts[i+1])); }return result; }
    static QuestionDefinition order() {
        return new QuestionDefinition(QuestionType.SENTENCE_ORDER,LearningFixtures.prompt("Xếp thành câu.",null,parts("t1","She","t2","in the evening","t3","coffee","t4","drinks","t5","never"),null,null,null),
                new Rules(null,null,List.of(List.of("t1","t5","t4","t3","t2")),null,null,false,false),"E","X",null);
    }
    static QuestionDefinition correction() {
        return new QuestionDefinition(QuestionType.ERROR_CORRECTION,LearningFixtures.prompt("The train is leaving at 7.",null,null,null,parts("e1","The train","e2","is leaving","e3","at 7"),null),
                new Rules(List.of("leaves"),null,null,null,"e2",false,false),"E","X",null);
    }
    static QuestionDefinition evidence() {
        return new QuestionDefinition(QuestionType.READING_EVIDENCE,LearningFixtures.prompt("How does Mai travel?",parts("o1","By train","o2","By car"),null,parts("s1","Mai drives.","s2","She likes books."),null,null),
                new Rules(null,List.of("o2"),null,List.of("s1"),null,false,false),"E","X",null);
    }
    static QuestionDefinition word() {
        return new QuestionDefinition(QuestionType.WORD_ASSEMBLY,LearningFixtures.prompt("Ghép từ.",null,parts("a","dy","b","stu"),null,null,null),new Rules(List.of("study"),null,null,null,null,false,false),"E","X",null);
    }
    Answer one(QuestionDefinition d,String text) { return answers.parse(text,List.of(q(d)),null,List.of(1)).get(1); }
    void correct(QuestionDefinition d,String... texts) { for(String text:texts) { assertThat(grader.grade(d,one(d,text)).correct()).describedAs(text).isTrue(); } }
    @Test void everyQuestionTypeAcceptsShownNumbersStoredIdsAndNaturalText() {
        correct(LearningFixtures.choice(),"A","a","a.","1=A","First choice");
        correct(LearningFixtures.text(),"make"," MAKE! ","1=make");
        correct(order(),"1 5 4 3 2","t1,t5,t4,t3,t2","1,5,4,3,2","She never drinks coffee in the evening.","she never drinks coffee in the evening");
        correct(word(),"2 1","b,a","study");
        correct(correction(),"2|leaves","e2|leaves","2 leaves","2 -> leaves","is leaving|leaves");
        correct(evidence(),"B 1","B|s1","b1","B, 1");
    }
    @Test void wrongButCompleteAnswersAreGradedAndUnreadableOnesAreNot() {
        assertThat(grader.grade(order(),one(order(),"1 2 3 4 5")).correct()).isFalse();
        for(String text:List.of("1 5 4 3","1 1 4 3 2","6 5 4 3 2","She drinks coffee")) { assertThatThrownBy(()->one(order(),text)).hasMessageContaining("đủ các mảnh"); }
        assertThatThrownBy(()->one(LearningFixtures.choice(),"C")).hasMessageContaining("A đến B");
        assertThatThrownBy(()->one(correction(),"9|leaves")).hasMessageContaining("1 đến 3");
        assertThatThrownBy(()->one(correction(),"leaves")).hasMessageContaining("cách sửa");
        assertThatThrownBy(()->one(evidence(),"B")).hasMessageContaining("câu chứng minh");
        assertThatThrownBy(()->one(LearningFixtures.text()," ")).isInstanceOf(LearningProblem.class);
        assertThatThrownBy(()->one(LearningFixtures.text(),null)).isInstanceOf(LearningProblem.class);
    }
    static QuestionDefinition letters(String word) {
        List<Part> tiles=new ArrayList<>();for(int i=word.length()-1;i>=0;i--) { tiles.add(new Part("t"+(word.length()-i),word.substring(i,i+1))); }
        return new QuestionDefinition(QuestionType.WORD_ASSEMBLY,LearningFixtures.prompt("Ghép các chữ cái thành từ đúng.",null,tiles,null,null,null),new Rules(List.of(word),null,null,null,null,false,false),"E","X",null);
    }
    @Test void spelledWordsNeedEveryLetterOfAnyLengthAndNoVietnameseAccent() {
        correct(letters("highlight"),"highlight","HighLight","1. highlight","1 highlight","h/i/g/h/l/i/g/h/t");
        correct(letters("accommodation"),"accommodation");correct(letters("responsibilities"),"responsibilities");
        correct(letters("dog"),"3 2 1","t3,t2,t1");
        assertThat(grader.grade(letters("dog"),one(letters("dog"),"god")).correct()).isFalse();
        for(String text:List.of("highligh","highlights","1 2 3")) { assertThatThrownBy(()->one(letters("highlight"),text)).hasMessageContaining("đủ các chữ").hasMessageNotContaining("số thứ tự"); }
        assertThatThrownBy(()->one(letters("highlight"),"hightlíght")).hasMessageContaining("bộ gõ");
        var set=List.of(q(LearningFixtures.choice()),q(word()),q(letters("dog")));var open=List.of(1,2,3);
        for(String text:List.of("2. study","2 study","2) study","study","2 1","2=study")) { assertThat(answers.parse(text,set,2,open).get(2).tileIds()).describedAs(text).containsExactly("b","a"); }
        assertThat(answers.parse("3 2 1",set,3,open).get(3).tileIds()).containsExactly("t3","t2","t1");
    }
    @Test void vietnameseTypingAccidentsAreAskedAgainButEnglishAccentsInTheKeyPass() {
        assertThatThrownBy(()->one(LearningFixtures.text(),"mâke")).hasMessageContaining("bộ gõ");assertThatThrownBy(()->one(LearningFixtures.text(),"cảm ơn")).hasMessageContaining("bộ gõ");
        var cafe=new QuestionDefinition(QuestionType.TEXT_INPUT,LearningFixtures.prompt("___",null,null,null,null,null),new Rules(List.of("café"),null,null,null,null,false,false),"E","X",null);
        correct(cafe,"café");
    }
    @Test void replyMeansTheRepliedQuestionUnlessTheMessageUsesEquals() {
        var set=List.of(q(LearningFixtures.choice()),q(LearningFixtures.choice()),q(correction()));var open=List.of(1,2,3);
        assertThat(answers.parse("2 a",set,3,open)).containsOnlyKeys(3).satisfies(all->assertThat(all.get(3).segmentId()).isEqualTo("e2"));
        assertThat(answers.parse("2: leaves",set,3,open)).containsOnlyKeys(3);assertThat(answers.parse("2. leaves",set,3,open)).containsOnlyKeys(3);
        assertThat(answers.parse("2=a",set,3,open)).containsOnlyKeys(2);assertThat(answers.parse("1=a 2=b",set,3,open)).containsOnlyKeys(1,2);
        assertThat(answers.parse("2 a",set,null,open)).containsOnlyKeys(2);
    }
    @Test void replyMayRepeatTheNumberOfItsQuestion() {
        var set=List.of(q(LearningFixtures.choice()),q(LearningFixtures.text()),q(correction()));var open=List.of(1,2,3);
        for(String text:List.of("2. make","2) make","2: make","2 make","2.make","2=make","make")) { assertThat(answers.parse(text,set,2,open).get(2).text()).describedAs(text).isEqualTo("make"); }
        assertThat(answers.parse("3 make",set,2,open).get(2).text()).isEqualTo("3 make");assertThat(answers.parse("2:30",set,2,open).get(2).text()).isEqualTo("2:30");
        for(String text:List.of("1. A","1A","1) a","A")) { assertThat(answers.parse(text,set,1,open).get(1).optionId()).describedAs(text).isEqualTo("a"); }
        var hours=new QuestionDefinition(QuestionType.TEXT_INPUT,LearningFixtures.text().prompt(),new Rules(List.of("2 hours"),null,null,null,null,false,false),"E","X",null);
        var numbers=List.of(q(LearningFixtures.choice()),q(hours));
        for(String text:List.of("2 hours","2. 2 hours")) { assertThat(answers.parse(text,numbers,2,List.of(1,2)).get(2).text()).describedAs(text).isEqualTo("2 hours"); }
        correct(LearningFixtures.text(),"1 make","1. make");
    }
    @Test void severalQuestionsAcceptPartsLettersAndRepliesButNeverGuess() {
        var set=List.of(q(LearningFixtures.choice()),q(LearningFixtures.text()),q(LearningFixtures.choice()));var open=List.of(1,2,3);
        assertThat(answers.parse("1=B\n2=x=y\n3. A",set,null,open)).hasSize(3).satisfies(all->assertThat(all.get(2).text()).isEqualTo("x=y"));
        assertThat(answers.parse("2=make",set,null,open)).containsOnlyKeys(2);
        assertThat(answers.parse("1B 3a",set,null,open)).containsOnlyKeys(1,3);assertThat(answers.parse("1=B, 3=A",set,null,open)).containsOnlyKeys(1,3);
        assertThat(answers.parse("make",set,2,open).get(2).text()).isEqualTo("make");assertThat(answers.parse("8:50",set,2,open).get(2).text()).isEqualTo("8:50");
        assertThat(answers.parse("make",set,null,List.of(2))).containsOnlyKeys(2);
        assertThatThrownBy(()->answers.parse("B",set,null,open)).hasMessageContaining("số câu");
        assertThatThrownBy(()->answers.parse("1=B\n1=A",set,null,open)).hasMessageContaining("lặp");
        assertThatThrownBy(()->answers.parse("4=A",set,null,open)).hasMessageContaining("không có câu 4");
        assertThatThrownBy(()->answers.parse("1=B\nmake",set,null,open)).hasMessageContaining("số câu=đáp án");
    }
}
