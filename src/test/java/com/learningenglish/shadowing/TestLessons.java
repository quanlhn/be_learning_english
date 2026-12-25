package com.learningenglish.shadowing;

import java.util.UUID;
import com.learningenglish.learning.ShadowingContentAuthoringService;
import org.springframework.jdbc.core.JdbcTemplate;

/** Opens the operator importer and the synthesized tone to tests of other packages. */
public final class TestLessons {
    private TestLessons() { }
    public static byte[] wav(int seconds) { return WavAudioTest.wav(seconds); }
    public static void publish(JdbcTemplate jdbc,ShadowingContentAuthoringService author,ShadowingImportCommand.Manifest manifest,UUID lesson) {
        ShadowingImportCommand.publish(jdbc,author,manifest,wav(2),2000,lesson.toString().replace("-","")+"a".repeat(32));
    }
}
