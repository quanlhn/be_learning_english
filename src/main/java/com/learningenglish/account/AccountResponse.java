package com.learningenglish.account;

import java.util.Map;
import java.util.UUID;

public record AccountResponse(UUID id, String email, EnglishLevel defaultLevel,
        Map<StudyArea, EnglishLevel> areaLevels, Map<StudyArea, EnglishLevel> effectiveLevels,
        boolean levelConfigured) {
}
