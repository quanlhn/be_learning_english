package com.learningenglish.match;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;
import org.springframework.stereotype.Component;

@Component
public class MatchRanking {
    public record Score(UUID playerId, String name, int correct, long correctTimeMillis) { }
    public record Ranked(UUID playerId, MatchDtos.LeaderboardRow row) { }
    public List<Ranked> rank(List<Score> values) {
        var sorted = values.stream().sorted(Comparator.comparingInt(Score::correct).reversed()
                .thenComparingLong(Score::correctTimeMillis).thenComparing(value -> value.playerId().toString())).toList();
        List<Ranked> result = new ArrayList<>();
        int rank = 0;
        Score previous = null;
        for (int i = 0; i < sorted.size(); i++) {
            Score value = sorted.get(i);
            if (previous == null || value.correct() != previous.correct() || value.correctTimeMillis() != previous.correctTimeMillis()) { rank = i + 1; }
            result.add(new Ranked(value.playerId(), new MatchDtos.LeaderboardRow(rank, value.name(), value.correct(), value.correct(), value.correctTimeMillis())));
            previous = value;
        }
        return List.copyOf(result);
    }
}
