package com.learningenglish.telegram;

import java.time.*;
import java.util.*;
import com.learningenglish.account.*;
import com.learningenglish.learning.*;
import com.learningenglish.learning.LearningDtos.*;
import com.learningenglish.learning.QuestionDefinition.*;
import org.junit.jupiter.api.Test;
import static org.assertj.core.api.Assertions.*;

class TelegramFormatTest {
    static final ZoneId VIETNAM=ZoneId.of("Asia/Ho_Chi_Minh");
    final TelegramFormat format=new TelegramFormat();
    final UUID delivery=UUID.randomUUID();
    List<TelegramMessage> render(QuestionDefinition... definitions) {
        var questions=Arrays.stream(definitions).map(TelegramAnswersTest::q).toList();
        return format.questions(delivery,format.intro(TelegramDtos.Purpose.NEW_LEARNING,StudyArea.GRAMMAR,EnglishLevel.C1,questions.size(),questions.size()),questions,java.util.stream.IntStream.rangeClosed(1,questions.size()).boxed().toList());
    }
    static void balanced(String html) {
        Deque<String> open=new ArrayDeque<>();var tag=java.util.regex.Pattern.compile("<(/?)(\\w+)[^>]*>").matcher(html);
        while(tag.find()) { if(tag.group(1).isEmpty()) { open.push(tag.group(2)); } else { assertThat(open.poll()).isEqualTo(tag.group(2)); } }
        assertThat(open).isEmpty();assertThat(html.replaceAll("&(amp|lt|gt|quot);","").replaceAll("</?(b|i|code|a)( href=\"[^\"<>]*\")?>","")).doesNotContain("<",">","&");
    }
    @Test void choiceHasButtonsWithinTheTelegramLimitAndNoInternalId() {
        var message=render(LearningFixtures.choice()).get(0);
        assertThat(message.html()).contains("Học mới: Ngữ pháp C1","<b>A.</b> First choice","Bấm nút").doesNotContain(delivery.toString(),"Câu 1/1");
        assertThat(message.buttons()).singleElement().satisfies(row->assertThat(row).extracting(TelegramMessage.Button::label).containsExactly("A","B"));
        assertThat(message.buttons().get(0)).allSatisfy(button->{
            assertThat(button.data().getBytes(java.nio.charset.StandardCharsets.UTF_8).length).isLessThanOrEqualTo(64);
            var match=TelegramFormat.CHOICE.matcher(button.data());assertThat(match.matches()).isTrue();assertThat(TelegramFormat.longId(match.group(1))).isEqualTo(delivery);
        });
    }
    @Test void unansweredMessagesNeverCarryKeyExplanationExampleOrTranscript() {
        for(var definition:List.of(LearningFixtures.listening(),LearningFixtures.choice(),LearningFixtures.text(),TelegramAnswersTest.order(),TelegramAnswersTest.correction(),TelegramAnswersTest.evidence(),TelegramAnswersTest.word())) {
            var secret=new QuestionDefinition(definition.type(),definition.prompt(),definition.rules(),"SECRET-WHY","SECRET-EXAMPLE","SECRET-TRANSCRIPT","SECRET-HINT");
            for(var message:render(secret,secret)) { balanced(message.html());assertThat(message.stored()).doesNotContain("SECRET","correctOptionIds","acceptedText"); }
        }
        assertThat(render(LearningFixtures.text()).get(0).html()).doesNotContain("make");
        assertThat(render(LearningFixtures.text()).get(0).buttons()).isEmpty();
    }
    @Test void contentIsEscapedAndLongPassagesSplitWithoutBreakingMarkup() {
        String passage="Tom & Jerry <script> said \"hi\" 🙂. ".repeat(400);
        var definition=new QuestionDefinition(QuestionType.SINGLE_CHOICE,new Prompt("Line <1>\nLine & 2","Which & why? "+"x<y ".repeat(1500),passage,TelegramAnswersTest.parts("o1","<b>bold</b>","o2","a & b"),null,null,null,null),
                new Rules(null,List.of("o1"),null,null,null,false,false),"E","X",null);
        var messages=render(definition);assertThat(messages.size()).isGreaterThan(3);
        assertThat(messages).allSatisfy(message->{ balanced(message.html());assertThat(message.html().length()).isLessThanOrEqualTo(4096); });
        assertThat(messages.subList(0,messages.size()-1)).allSatisfy(message->assertThat(message.buttons()).isEmpty());assertThat(messages.get(messages.size()-1).buttons()).isNotEmpty();
        String visible=String.join(" ",messages.stream().map(TelegramMessage::html).toList()).replaceAll("</?[bi]>","").replace("&lt;","<").replace("&gt;",">").replace("&quot;","\"").replace("&amp;","&").replaceAll("\\s+"," ");
        assertThat(visible).contains(passage.strip().replaceAll("\\s+"," "),"<b>bold</b>");
        var word=TelegramHtml.split("🙂".repeat(9000));assertThat(String.join("",word)).isEqualTo("🙂".repeat(9000));assertThat(word).allMatch(part->part.length()<=TelegramHtml.LIMIT);
    }
    @Test void passageIsNotRepeatedWhenItsSentencesAreNumbered() {
        var base=TelegramAnswersTest.evidence();var p=base.prompt();
        var definition=new QuestionDefinition(base.type(),new Prompt(p.instruction(),p.text(),"Mai drives. She likes books.",p.options(),null,p.sentences(),null,null),base.rules(),"E","X",null);
        assertThat(render(definition).get(0).html()).containsOnlyOnce("Mai drives.").contains("<b>1.</b> Mai drives.");
    }
    @Test void tileQuestionsReplaceTheWebTappingInstruction() {
        var base=TelegramAnswersTest.order();var p=base.prompt();
        var definition=new QuestionDefinition(base.type(),new Prompt("Bấm các thẻ theo đúng thứ tự.",p.text(),null,null,p.tiles(),null,null,null),base.rules(),"E","X",null);
        assertThat(render(definition).get(0).html()).doesNotContain("Bấm các thẻ").contains("Nhắn thứ tự các mảnh, ví dụ <code>3 1 2</code>");
    }
    @Test void spellingShowsTheLettersInOneLineAndAsksForTheWholeWord() {
        var definition=new QuestionDefinition(QuestionType.WORD_ASSEMBLY,new Prompt("Ghép các chữ cái thành từ đúng.","học (5 chữ cái)",null,null,TelegramAnswersTest.parts("t1","d","t2","y","t3","s","t4","u","t5","t"),null,null,null),
                new Rules(List.of("study"),null,null,null,null,false,false),"E","X",null);
        var html=render(definition).get(0).html();balanced(html);
        assertThat(html).endsWith("<code>d/y/s/u/t</code>\n\nNhắn cả từ ghép được.").doesNotContain("<b>1.</b>","thứ tự","mảnh");
        assertThat(render(LearningFixtures.choice(),definition).get(1).html()).endsWith("Reply tin này với cả từ ghép được. Không Reply thì thêm <code>2=</code> ở đầu.");
        assertThat(render(TelegramAnswersTest.word()).get(0).html()).contains("<code>dy / stu</code>");
        var id=UUID.randomUUID();var wrong=new TelegramDtos.ItemResult(1,id,new Answer(null,null,List.of("t1","t2","t3","t4","t5"),null,null,null),false,new Feedback(null,null,null,null,null,null,null,null),format.solution(definition),Instant.EPOCH);
        assertThat(format.feedback(new TelegramDtos.Result(1,0,Instant.EPOCH,List.of(wrong)),List.of(),VIETNAM,version->Optional.of(definition.prompt())).get(0).html()).contains("Bạn trả lời: dysut","Đáp án: study");
    }
    @Test void feedbackIsReadableAndUsesTheLearnersTimeZone() {
        var definition=TelegramAnswersTest.order();var id=UUID.randomUUID();
        var wrong=new TelegramDtos.ItemResult(1,id,new Answer(null,null,List.of("t1","t2","t3","t4","t5"),null,null,null),false,new Feedback(null,null,null,null,null,"Vì <never> đứng trước động từ.","She never drinks.",null),format.solution(definition),Instant.parse("2026-12-24T13:30:00Z"));
        var html=format.feedback(new TelegramDtos.Result(1,0,Instant.EPOCH,List.of(wrong)),List.of(),VIETNAM,version->version.equals(id)?Optional.of(definition.prompt()):Optional.empty()).get(0).html();
        balanced(html);assertThat(html).contains("Chưa đúng","Bạn trả lời: She in the evening coffee drinks never","Đáp án: She never drinks coffee in the evening","&lt;never&gt;","Ôn lại lúc 20:30, 24/12/2026").doesNotContain("t1","2026-12-24T");
        assertThat(format.solution(LearningFixtures.choice())).isEqualTo("A (First choice)");assertThat(format.solution(TelegramAnswersTest.correction())).isEqualTo("is leaving → leaves");
        assertThat(format.solution(TelegramAnswersTest.evidence())).isEqualTo("B (By car), câu chứng minh 1");
    }
    @Test void hintsOfLongerLessonsLeadWithReplyAndNeverMixTheirDigits() {
        var messages=render(LearningFixtures.choice(),TelegramAnswersTest.correction(),TelegramAnswersTest.order(),LearningFixtures.text());
        assertThat(messages.get(1).html()).endsWith("Reply tin này với số của phần sai và cách sửa, ví dụ <code>1 cách sửa</code>. Không Reply thì thêm <code>2=</code> ở đầu.").doesNotContain("|");
        assertThat(messages.get(2).html()).contains("Reply tin này với thứ tự các mảnh, ví dụ <code>2 1 3</code>, hoặc gõ cả câu. Không Reply thì thêm <code>3=</code> ở đầu.");
        assertThat(messages.get(3).html()).endsWith("Reply tin này với phần cần điền. Không Reply thì thêm <code>4=</code> ở đầu.");
    }
    @Test void newMistakesAreReviewableNowAndLostQuestionsAreNamed() {
        Instant at=Instant.parse("2026-12-24T03:00:00Z");var fb=new Feedback(null,null,null,null,null,null,null,null);
        var item=new TelegramDtos.ItemResult(1,UUID.randomUUID(),new Answer("b",null,null,null,null,null),false,fb,"A",at);
        var html=format.feedback(new TelegramDtos.Result(1,0,at,List.of(item)),List.of(2,3),VIETNAM,id->Optional.empty()).get(0).html();
        assertThat(html).contains("Ôn lại được ngay: gõ /on","Câu 2, 3 không gửi được nên không tính.").doesNotContain("Ôn lại lúc");
    }
    @Test void chatWordsAndBareCommandsAreNotAnswersButPlausibleEnglishIs() {
        for(String text:List.of("ok","OK!","oke nhé","hi","Hello bot","thanks","ok thanks","Cảm ơn bạn nhiều","vâng","dạ vâng ạ","xin chào","👍","...")) { assertThat(TelegramChatter.hint(text,true)).describedAs(text).isPresent(); }
        assertThat(TelegramChatter.hint("hoc",true).orElseThrow()).contains("/hoc");assertThat(TelegramChatter.hint("Tạm dừng",true).orElseThrow()).contains("/tamdung");
        assertThat(TelegramChatter.hint("học ngữ pháp C1 3",true).orElseThrow()).contains("/hoc ngu phap c1 3");assertThat(TelegramChatter.hint("on",false).orElseThrow()).contains("/on");
        for(String text:List.of("no","yes","on","on time","help","B","made","okay-ish plan","highlight","1=ok","1=what?","dance","she thanks him","met","an","to do","had been","would have been told")) { assertThat(TelegramChatter.hint(text,true)).describedAs(text).isEmpty(); }
        for(String text:List.of("cái này khó thế","what is this?","can you give me another one","cau nay kho qua","minh lam sau nhe","sorry bot")) { assertThat(TelegramChatter.hint(text,true)).describedAs(text).isPresent(); }
        assertThat(TelegramChatter.hint(null,true)).isEmpty();
    }
    @Test void aChatWordSpelledWithAllGivenLettersIsAnAnswerOnlyToThatQuestion() {
        var help=assembly("p","l","e","h");var recipe=assembly("e","i","r","p","e","c");
        for(String text:List.of("help","Help","h e l p","pleh")) { assertThat(TelegramChatter.hint(text,help)).describedAs(text).isEmpty(); }
        assertThat(TelegramChatter.hint("help",recipe).orElseThrow()).contains("/help");assertThat(TelegramChatter.hint("hoc",help).orElseThrow()).contains("/hoc");
        for(String text:List.of("skip","sorry","ok","bo qua cau nay")) { assertThat(TelegramChatter.hint(text,help)).describedAs(text).isPresent(); }
        assertThat(TelegramChatter.hint("skip",assembly("s","k","i","p"))).isEmpty();assertThat(TelegramChatter.hint("help",(QuestionDefinition)null)).isPresent();
    }
    private QuestionDefinition assembly(String... letters) {
        List<Part> tiles=new ArrayList<>();for(String letter:letters) { tiles.add(new Part("t"+(tiles.size()+1),letter)); }
        return new QuestionDefinition(QuestionType.WORD_ASSEMBLY,new Prompt("Ghép các chữ cái thành từ đúng.",null,null,null,tiles,null,null,null),null,"E","X",null);
    }
    @Test void streakCrossesBothClockChanges() {
        // Berlin: 25 hours on 27 October 2030, 23 hours on 31 March 2030.
        var berlin=ZoneId.of("Europe/Berlin");
        for(var days:List.of(List.of(LocalDate.of(2030,10,26),LocalDate.of(2030,10,27),LocalDate.of(2030,10,28)),List.of(LocalDate.of(2030,3,30),LocalDate.of(2030,3,31),LocalDate.of(2030,4,1)))) {
            var late=days.stream().map(day->new TelegramStats.Graded(day.atTime(23,30).atZone(berlin).toInstant(),1,1)).toList();
            var early=days.stream().map(day->new TelegramStats.Graded(day.atTime(0,15).atZone(berlin).toInstant(),1,1)).toList();
            for(var graded:List.of(late,early)) {
                var stats=TelegramStats.of(graded,berlin,days.get(2).atTime(23,45).atZone(berlin).toInstant());
                assertThat(stats.currentStreakDays()).isEqualTo(3);assertThat(stats.longestStreakDays()).isEqualTo(3);
                assertThat(stats.lastSevenDays().subList(4,7)).allSatisfy(day->assertThat(day.questions()).isEqualTo(1));
            }
        }
    }
    @Test void storedMessageKeepsPositionAndOldPlainTextStaysReadable() {
        var stored=new TelegramMessage("<b>x</b>",List.of(List.of(new TelegramMessage.Button("A","hoc"))),2).stored();
        assertThat(TelegramMessage.position(stored)).isEqualTo(2);assertThat(TelegramMessage.body(stored)).containsEntry("parse_mode","HTML").containsKey("reply_markup").doesNotContainKey("position");
        assertThat(TelegramMessage.body("Lượt cũ <1>")).isEqualTo(Map.of("text","Lượt cũ <1>"));assertThat(TelegramMessage.position("Lượt cũ")).isNull();
        balanced(format.help("a < b").html());
    }
    @Test void commandsAndOptionsAreParsedWithOrWithoutAccents() {
        assertThat(TelegramCommand.parse("/HOC@learn_test_bot ngữ pháp C1 3").orElseThrow().options()).contains(new TelegramCommand.Options(StudyArea.GRAMMAR,EnglishLevel.C1,3));
        assertThat(TelegramCommand.parse("/hoc tuvung").orElseThrow().options()).contains(new TelegramCommand.Options(StudyArea.VOCABULARY,null,null));
        assertThat(TelegramCommand.parse("/on đọc 5 câu").orElseThrow().options()).contains(new TelegramCommand.Options(StudyArea.READING,null,5));
        assertThat(TelegramCommand.parse("/on").orElseThrow().options()).contains(TelegramCommand.Options.NONE);
        for(String bad:List.of("/hoc 11","/hoc 0","/hoc toan","/hoc nghe doc","/hoc b1 c1")) { assertThat(TelegramCommand.parse(bad).orElseThrow().options()).describedAs(bad).isEmpty(); }
        assertThat(TelegramCommand.parse("/xyz").orElseThrow().name()).isEqualTo(TelegramCommand.Name.UNKNOWN);
        assertThat(TelegramCommand.parse("/meɪd/")).isEmpty();assertThat(TelegramCommand.parse("hoc")).isEmpty();assertThat(TelegramCommand.parse(null)).isEmpty();
    }
    @Test void streakUsesLocalDaysKeepsYesterdayAndResetsAfterAGap() {
        Instant now=Instant.parse("2030-01-10T01:00:00Z");
        var days=List.of(graded("2030-01-09T17:30:00Z"),graded("2030-01-09T10:00:00Z"),graded("2030-01-08T10:00:00Z"),graded("2030-01-03T10:00:00Z"),graded("2030-01-04T10:00:00Z"),graded("2030-01-05T10:00:00Z"),graded("2030-01-06T10:00:00Z"));
        var stats=TelegramStats.of(days,VIETNAM,now);
        assertThat(stats.currentStreakDays()).isEqualTo(3);assertThat(stats.longestStreakDays()).isEqualTo(4);assertThat(stats.practisedToday()).isTrue();
        assertThat(stats.lastSevenDays()).hasSize(7).last().isEqualTo(new TelegramDtos.DayActivity(LocalDate.of(2030,1,10),3,2));
        var tomorrow=TelegramStats.of(days,VIETNAM,now.plus(Duration.ofDays(1)));assertThat(tomorrow.currentStreakDays()).isEqualTo(3);assertThat(tomorrow.practisedToday()).isFalse();
        assertThat(TelegramStats.of(days,VIETNAM,now.plus(Duration.ofDays(2))).currentStreakDays()).isZero();
        assertThat(TelegramStats.of(List.of(),VIETNAM,now).longestStreakDays()).isZero();
    }
    private TelegramStats.Graded graded(String at) { return new TelegramStats.Graded(Instant.parse(at),3,2); }
}
