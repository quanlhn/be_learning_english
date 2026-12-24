package com.learningenglish.telegram;

import java.util.UUID;
import org.junit.jupiter.api.Test;
import static org.assertj.core.api.Assertions.*;

/** With the real dictionary: a button for a word that is gone must not roll back the update. */
class TelegramMissingWordIT extends TelegramBotSupport {
    @Test void saysThatTheWordIsGone() {
        say("/help");
        assertThat(updates.process(tap(user, "w:" + TelegramFormat.shortId(UUID.randomUUID()))).text()).contains("không còn trong từ điển");
    }
}
