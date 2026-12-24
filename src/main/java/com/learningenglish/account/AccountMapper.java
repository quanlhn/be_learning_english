package com.learningenglish.account;

import java.util.EnumMap;
import java.util.Map;

import org.springframework.stereotype.Component;

@Component
public class AccountMapper {

    public AccountResponse toResponse(Account account) {
        Map<StudyArea, EnglishLevel> overrides = account.getAreaLevels();
        Map<StudyArea, EnglishLevel> effective = new EnumMap<>(StudyArea.class);
        if (account.getDefaultLevel() != null) {
            for (StudyArea area : StudyArea.values()) {
                effective.put(area, overrides.getOrDefault(area, account.getDefaultLevel()));
            }
        }
        return new AccountResponse(account.getId(), account.getEmail(), account.getDefaultLevel(),
                overrides, Map.copyOf(effective), account.getDefaultLevel() != null,account.getRoles(),account.getAvatar());
    }
}
