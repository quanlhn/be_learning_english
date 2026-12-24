package com.learningenglish.telegram;

import java.time.*;
import java.util.*;
import com.learningenglish.account.*;
import com.learningenglish.learning.LearningProblem;
import org.junit.jupiter.api.Test;
import static org.assertj.core.api.Assertions.*;

class TelegramTimesTest {
    final TelegramTimes times=new TelegramTimes();
    /** One time a day without options, as older clients send it. */
    static TelegramDtos.ScheduleRequest once(Set<DayOfWeek> days,LocalTime time,String zone,StudyArea area,EnglishLevel level,TelegramDtos.Purpose purpose,int count,boolean enabled) {
        return new TelegramDtos.ScheduleRequest(days,time,null,zone,area,level,purpose,count,enabled,null,null,null);
    }
    static TelegramDtos.ScheduleRequest several(String zone,String quietFrom,String quietTo,String... times) {
        return new TelegramDtos.ScheduleRequest(EnumSet.allOf(DayOfWeek.class),null,Arrays.stream(times).map(LocalTime::parse).toList(),zone,StudyArea.GRAMMAR,EnglishLevel.B2,TelegramDtos.Purpose.REVIEW,3,true,
                null,quietFrom==null?null:LocalTime.parse(quietFrom),quietTo==null?null:LocalTime.parse(quietTo));
    }
    TelegramDtos.ScheduleRequest request(String zone,String time,DayOfWeek day,int count) {
        return once(Set.of(day),LocalTime.parse(time),zone,StudyArea.GRAMMAR,EnglishLevel.B2,TelegramDtos.Purpose.NEW_LEARNING,count,true);
    }
    @Test void weekdaysAndVietnamTimezoneUseNextFutureSlot() {
        var r=request("Asia/Ho_Chi_Minh","20:30",DayOfWeek.MONDAY,1);
        assertThat(times.next(r,Instant.parse("2030-01-07T13:30:00Z"))).isEqualTo(Instant.parse("2030-01-14T13:30:00Z"));
        assertThat(times.next(r,Instant.parse("2030-01-07T13:29:59Z"))).isEqualTo(Instant.parse("2030-01-07T13:30:00Z"));
    }
    @Test void dstGapMovesForwardAndOverlapRunsOnce() {
        assertThat(times.next(request("America/New_York","02:30",DayOfWeek.SUNDAY,3),Instant.parse("2026-03-08T00:00:00Z")))
                .isEqualTo(Instant.parse("2026-03-08T07:30:00Z"));
        assertThat(times.next(request("America/New_York","01:30",DayOfWeek.SUNDAY,5),Instant.parse("2026-11-01T05:30:00Z")))
                .isEqualTo(Instant.parse("2026-11-08T06:30:00Z"));
    }
    @Test void rejectsUnsupportedCountInvalidTimezoneOrSubMinuteTime() {
        assertThatThrownBy(()->times.next(request("bad/zone","20:30",DayOfWeek.MONDAY,1),Instant.EPOCH)).isInstanceOf(LearningProblem.class);
        assertThatThrownBy(()->times.next(request("UTC","20:30",DayOfWeek.MONDAY,11),Instant.EPOCH)).isInstanceOf(LearningProblem.class);
        assertThatThrownBy(()->times.next(request("UTC","20:30:01",DayOfWeek.MONDAY,1),Instant.EPOCH)).isInstanceOf(LearningProblem.class);
    }
    @Test void severalTimesRunInOrderAndOnceWhenAGapJoinsThem() {
        var r=several("Asia/Ho_Chi_Minh",null,null,"20:30","07:00","12:00");Instant at=Instant.parse("2030-01-07T00:00:00Z");
        assertThat(at=times.next(r,at)).isEqualTo("2030-01-07T05:00:00Z");assertThat(at=times.next(r,at)).isEqualTo("2030-01-07T13:30:00Z");assertThat(times.next(r,at)).isEqualTo("2030-01-08T00:00:00Z");
        var gap=several("America/New_York",null,null,"02:30","03:00","03:30");at=Instant.parse("2026-03-08T05:00:00Z"); // 02:30 becomes 03:30.
        assertThat(at=times.next(gap,at)).isEqualTo("2026-03-08T07:00:00Z");assertThat(at=times.next(gap,at)).isEqualTo("2026-03-08T07:30:00Z");assertThat(times.next(gap,at)).isEqualTo("2026-03-09T06:30:00Z");
    }
    @Test void quietHoursCrossMidnightAndEndIsNotQuiet() {
        var night=several("Asia/Ho_Chi_Minh","22:00","07:00","07:00","21:59");times.next(night,Instant.EPOCH);
        assertThat(times.quietEnd(night,Instant.parse("2030-01-07T14:59:59Z"))).isEmpty();
        assertThat(times.quietEnd(night,Instant.parse("2030-01-07T15:00:00Z"))).contains(Instant.parse("2030-01-08T00:00:00Z"));
        assertThat(times.quietEnd(night,Instant.parse("2030-01-07T23:59:59Z"))).contains(Instant.parse("2030-01-08T00:00:00Z"));
        assertThat(times.quietEnd(night,Instant.parse("2030-01-08T00:00:00Z"))).isEmpty();
        var noon=several("UTC","12:00","13:00","07:00");
        assertThat(times.quietEnd(noon,Instant.parse("2030-01-07T12:30:00Z"))).contains(Instant.parse("2030-01-07T13:00:00Z"));assertThat(times.quietEnd(noon,Instant.parse("2030-01-07T23:00:00Z"))).isEmpty();
        // 01:30 happens twice on this day: the second quiet stretch ends at the second one.
        var overlap=several("America/New_York","00:00","01:30","07:00");
        assertThat(times.quietEnd(overlap,Instant.parse("2026-11-01T06:10:00Z"))).contains(Instant.parse("2026-11-01T06:30:00Z"));
    }
    @Test void rejectsTimesInsideQuietHoursAndHalfOrEmptyQuietHours() {
        for(var bad:List.of(several("UTC","22:00","07:00","23:00"),several("UTC","22:00","07:00","12:00","22:00"),several("UTC","22:00",null,"12:00"),several("UTC","22:00","22:00","12:00"),several("UTC","22:00:30","23:00","12:00"),
                several("UTC",null,null,"01:00","02:00","03:00","04:00","05:00","06:00","07:00")))
            assertThatThrownBy(()->times.next(bad,Instant.EPOCH)).isInstanceOf(LearningProblem.class);
    }
    @Test void enabledConfigurationRequiresSecretsAndRedactsThem() {
        assertThatThrownBy(()->new TelegramProperties(true,"bad","bot","short",Duration.ofMinutes(10))).isInstanceOf(IllegalArgumentException.class);
        var p=new TelegramProperties(true,"123:abcdefghijklmnopqrstuvwxyz","learn_test_bot","a".repeat(32),Duration.ofMinutes(10));
        assertThat(p.toString()).doesNotContain(p.botToken(),p.webhookSecret());
    }
}
