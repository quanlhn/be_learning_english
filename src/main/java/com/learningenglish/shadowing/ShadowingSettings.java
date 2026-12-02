package com.learningenglish.shadowing;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

@Component
public record ShadowingSettings(int maxBytes, int maxDurationSeconds, int retentionDays,
        int dailyUploads, int dailyAssessments, String ffmpeg, boolean assessmentEnabled,
        String azureRegion, String azureKey, boolean prosody, boolean workerEnabled) {
    public ShadowingSettings(
            @Value("${app.shadowing.max-bytes:2097152}") int maxBytes,
            @Value("${app.shadowing.max-duration-seconds:30}") int maxDurationSeconds,
            @Value("${app.shadowing.retention-days:7}") int retentionDays,
            @Value("${app.shadowing.daily-uploads:100}") int dailyUploads,
            @Value("${app.shadowing.daily-assessments:30}") int dailyAssessments,
            @Value("${app.shadowing.ffmpeg:}") String ffmpeg,
            @Value("${app.shadowing.assessment-enabled:false}") boolean assessmentEnabled,
            @Value("${app.shadowing.azure-region:}") String azureRegion,
            @Value("${app.shadowing.azure-key:}") String azureKey,
            @Value("${app.shadowing.prosody:false}") boolean prosody,
            @Value("${app.shadowing.worker-enabled:true}") boolean workerEnabled) {
        if (maxBytes < 32044 || maxBytes > 10485760 || maxDurationSeconds < 1 || maxDurationSeconds > 30
                || retentionDays < 1 || retentionDays > 365 || dailyUploads < 1 || dailyAssessments < 1) {
            throw new IllegalArgumentException("Invalid shadowing limits.");
        }
        if (assessmentEnabled && (!azureRegion.matches("[a-z0-9-]{2,40}") || azureKey.isBlank())) {
            throw new IllegalArgumentException("Azure Speech region and key are required when assessment is enabled.");
        }
        this.maxBytes=maxBytes; this.maxDurationSeconds=maxDurationSeconds; this.retentionDays=retentionDays;
        this.dailyUploads=dailyUploads; this.dailyAssessments=dailyAssessments; this.ffmpeg=ffmpeg;
        this.assessmentEnabled=assessmentEnabled; this.azureRegion=azureRegion; this.azureKey=azureKey;
        this.prosody=prosody; this.workerEnabled=workerEnabled;
    }
    @Override public String toString() { return "ShadowingSettings[credentials redacted]"; }
}
