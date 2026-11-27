package com.learningenglish.telegram;

import java.time.*;
import java.util.Set;
import com.learningenglish.account.*;
import com.learningenglish.learning.LearningProblem;
import org.junit.jupiter.api.Test;
import static org.assertj.core.api.Assertions.*;

class TelegramTimesTest {
    final TelegramTimes times=new TelegramTimes();
    TelegramDtos.ScheduleRequest request(String zone,String time,DayOfWeek day,int count) {
        return new TelegramDtos.ScheduleRequest(Set.of(day),LocalTime.parse(time),zone,StudyArea.GRAMMAR,EnglishLevel.B2,TelegramDtos.Purpose.NEW_LEARNING,count,true);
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
        assertThatThrownBy(()->times.next(request("UTC","20:30",DayOfWeek.MONDAY,2),Instant.EPOCH)).isInstanceOf(LearningProblem.class);
        assertThatThrownBy(()->times.next(request("UTC","20:30:01",DayOfWeek.MONDAY,1),Instant.EPOCH)).isInstanceOf(LearningProblem.class);
    }
    @Test void enabledConfigurationRequiresSecretsAndRedactsThem() {
        assertThatThrownBy(()->new TelegramProperties(true,"bad","bot","short",Duration.ofMinutes(10))).isInstanceOf(IllegalArgumentException.class);
        var p=new TelegramProperties(true,"123:abcdefghijklmnopqrstuvwxyz","learn_test_bot","a".repeat(32),Duration.ofMinutes(10));
        assertThat(p.toString()).doesNotContain(p.botToken(),p.webhookSecret());
    }
}
