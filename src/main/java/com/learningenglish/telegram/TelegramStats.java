package com.learningenglish.telegram;

import java.time.*;
import java.util.*;

/** Learning statistics from graded deliveries; a day counts in the learner's own time zone. */
final class TelegramStats {
    private TelegramStats() { }
    record Graded(Instant at,int total,int correct) { }
    static TelegramDtos.Statistics of(List<Graded> graded,ZoneId zone,Instant now) {
        LocalDate today=now.atZone(zone).toLocalDate();
        TreeMap<LocalDate,int[]> days=new TreeMap<>();int total=0,correct=0;
        for(var item:graded) {
            int[] day=days.computeIfAbsent(item.at().atZone(zone).toLocalDate(),key->new int[2]);
            day[0]+=item.total();day[1]+=item.correct();total+=item.total();correct+=item.correct();
        }
        int longest=0,run=0;LocalDate previous=null;
        for(var day:days.keySet()) { run=previous!=null && previous.plusDays(1).equals(day)?run+1:1;longest=Math.max(longest,run);previous=day; }
        // Today does not break the streak until the day is over.
        int current=0;
        for(LocalDate day=days.containsKey(today)?today:today.minusDays(1);days.containsKey(day);day=day.minusDays(1)) { current++; }
        List<TelegramDtos.DayActivity> week=new ArrayList<>();
        for(int i=6;i>=0;i--) { int[] day=days.getOrDefault(today.minusDays(i),new int[2]);week.add(new TelegramDtos.DayActivity(today.minusDays(i),day[0],day[1])); }
        return new TelegramDtos.Statistics(zone.getId(),graded.size(),total,correct,current,longest,days.containsKey(today),List.copyOf(week));
    }
}
