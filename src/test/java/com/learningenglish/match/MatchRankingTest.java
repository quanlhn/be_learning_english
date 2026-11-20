package com.learningenglish.match;

import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import static org.assertj.core.api.Assertions.assertThat;

class MatchRankingTest {
    private final MatchRanking ranking = new MatchRanking();
    @Test void moreCorrectAnswersWinBeforeCorrectAnswerTime() {
        var result = ranking.rank(List.of(new MatchRanking.Score(UUID.randomUUID(), "Fast", 1, 1),
                new MatchRanking.Score(UUID.randomUUID(), "Accurate", 2, 9000)));
        assertThat(result.get(0).row().displayName()).isEqualTo("Accurate");
    }
    @Test void lowerTimeWinsWhenScoresMatch() {
        var result = ranking.rank(List.of(new MatchRanking.Score(UUID.randomUUID(), "Slow", 2, 6000),
                new MatchRanking.Score(UUID.randomUUID(), "Fast", 2, 1000)));
        assertThat(result.get(0).row().displayName()).isEqualTo("Fast");
    }
    @Test void equalMetricsShareCompetitionRank() {
        var result = ranking.rank(List.of(new MatchRanking.Score(UUID.randomUUID(), "A", 2, 500),
                new MatchRanking.Score(UUID.randomUUID(), "B", 2, 500), new MatchRanking.Score(UUID.randomUUID(), "C", 0, 0)));
        assertThat(result.stream().map(value -> value.row().rank())).containsExactly(1, 1, 3);
    }
}
