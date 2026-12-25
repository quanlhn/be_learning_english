package com.learningenglish.shadowing;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

@Component
public record ShadowingSettings(int maxBytes, int maxDurationSeconds, int retentionDays,
        int dailyUploads, int dailyAssessments, String ffmpeg, boolean assessmentEnabled,
        String azureRegion, String azureKey, boolean prosody, boolean workerEnabled,
        String azureResource, int maxStoredMb, int totalStoredMb) {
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
            @Value("${app.shadowing.worker-enabled:true}") boolean workerEnabled,
            @Value("${app.shadowing.azure-resource:}") String azureResource,
            @Value("${app.shadowing.max-stored-mb:60}") int maxStoredMb,
            @Value("${app.shadowing.total-stored-mb:200}") int totalStoredMb) {
        if (maxBytes < 32044 || maxBytes > 10485760 || maxDurationSeconds < 1 || maxDurationSeconds > 30
                || retentionDays < 1 || retentionDays > 365 || dailyUploads < 1 || dailyAssessments < 1
                || maxStoredMb < 1 || totalStoredMb < maxStoredMb) {
            throw new IllegalArgumentException("Invalid shadowing limits.");
        }
        if (assessmentEnabled && (!azureRegion.matches("[a-z0-9-]{2,40}") || azureKey.isBlank())) {
            throw new IllegalArgumentException("Azure Speech region and key are required when assessment is enabled.");
        }
        if (!azureResource.isEmpty() && !azureResource.matches("[A-Za-z0-9][A-Za-z0-9-]{1,63}")) {
            throw new IllegalArgumentException("AZURE_SPEECH_RESOURCE must be a resource name, not a URL.");
        }
        this.maxBytes=maxBytes; this.maxDurationSeconds=maxDurationSeconds; this.retentionDays=retentionDays;
        this.dailyUploads=dailyUploads; this.dailyAssessments=dailyAssessments; this.ffmpeg=ffmpeg;
        this.assessmentEnabled=assessmentEnabled; this.azureRegion=azureRegion; this.azureKey=azureKey;
        this.prosody=prosody; this.workerEnabled=workerEnabled;
        this.azureResource=azureResource; this.maxStoredMb=maxStoredMb; this.totalStoredMb=totalStoredMb;
    }
    @Override public String toString() { return "ShadowingSettings[credentials redacted]"; }
}
