package com.learningenglish.account;

import java.util.List;

public record LearningOptionsResponse(List<EnglishLevel> learningLevels, List<StudyArea> studyAreas) {
}
