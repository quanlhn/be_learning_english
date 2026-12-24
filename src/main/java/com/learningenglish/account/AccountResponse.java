package com.learningenglish.account;

import java.util.Map;
import java.util.UUID;

public record AccountResponse(UUID id, String email, EnglishLevel defaultLevel,
        Map<StudyArea, EnglishLevel> areaLevels, Map<StudyArea, EnglishLevel> effectiveLevels,
        boolean levelConfigured, java.util.Set<AccountRole> roles, AvatarKey avatar) {
    public AccountResponse(UUID id,String email,EnglishLevel defaultLevel,Map<StudyArea,EnglishLevel> areaLevels,
            Map<StudyArea,EnglishLevel> effectiveLevels,boolean levelConfigured) {
        this(id,email,defaultLevel,areaLevels,effectiveLevels,levelConfigured,java.util.Set.of(AccountRole.LEARNER),null);
    }
}
