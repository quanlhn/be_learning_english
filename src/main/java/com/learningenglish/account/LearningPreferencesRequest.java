package com.learningenglish.account;

import java.util.Map;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record LearningPreferencesRequest(
        @NotNull EnglishLevel defaultLevel,
        @NotNull @Size(max = 5) Map<StudyArea, @NotNull EnglishLevel> areaLevels) {
}
