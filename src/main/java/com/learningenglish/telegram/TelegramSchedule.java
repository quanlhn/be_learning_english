package com.learningenglish.telegram;

import java.time.*;
import java.util.*;
import java.util.stream.Collectors;
import com.learningenglish.account.*;
import jakarta.persistence.*;

@Entity @Table(name="telegram_schedule")
public class TelegramSchedule {
    @Id private UUID accountId;
    @Column(nullable=false,length=100) private String days;
    @Column(nullable=false,length=8) private String localTime;
    @Column(nullable=false,length=80) private String zoneId;
    @Enumerated(EnumType.STRING) @Column(nullable=false,length=20) private StudyArea area;
    @Enumerated(EnumType.STRING) @Column(nullable=false,length=2) private EnglishLevel englishLevel;
    @Enumerated(EnumType.STRING) @Column(nullable=false,length=20) private TelegramDtos.Purpose purpose;
    private int questionCount;
    private boolean enabled;
    private Instant nextRunAt;
    protected TelegramSchedule() { }
    public TelegramSchedule(UUID owner) { accountId=owner; }
    public void replace(TelegramDtos.ScheduleRequest r, Instant next) {
        days=r.daysOfWeek().stream().sorted().map(Enum::name).collect(Collectors.joining(","));
        localTime=r.time().toString(); zoneId=r.timezone(); area=r.area(); englishLevel=r.level();
        purpose=r.purpose(); questionCount=r.questionCount(); enabled=r.enabled(); nextRunAt=enabled?next:null;
    }
    public TelegramDtos.ScheduleRequest request() { return new TelegramDtos.ScheduleRequest(
        Arrays.stream(days.split(",")).map(DayOfWeek::valueOf).collect(Collectors.toSet()), LocalTime.parse(localTime),
        zoneId, area, englishLevel, purpose, questionCount, enabled); }
    public TelegramDtos.ScheduleView view() { var r=request(); return new TelegramDtos.ScheduleView(r.daysOfWeek(),r.time(),zoneId,area,englishLevel,purpose,questionCount,enabled,nextRunAt); }
    public UUID getAccountId() { return accountId; }
    public Instant getNextRunAt() { return nextRunAt; }
    public boolean isEnabled() { return enabled; }
    public void advance(Instant next) { nextRunAt=next; }
    public void resume(Instant next) { enabled=true; nextRunAt=next; }
    public void pause() { enabled=false; nextRunAt=null; }
}
