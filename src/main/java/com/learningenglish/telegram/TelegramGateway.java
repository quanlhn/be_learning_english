package com.learningenglish.telegram;

/** Provider boundary. Exceptions intentionally omit tokens, private text and response bodies. */
public interface TelegramGateway {
    long send(String method, long chatId, String content);
    class SendFailure extends RuntimeException {
        private final String reason;
        private final Integer retryAfter;
        private final boolean uncertain;
        public SendFailure(String reason,Integer retryAfter,boolean uncertain) {
            super("Telegram delivery failed: " + reason); this.reason=reason; this.retryAfter=retryAfter; this.uncertain=uncertain;
        }
        public String reason() { return reason; }
        public Integer retryAfter() { return retryAfter; }
        public boolean uncertain() { return uncertain; }
    }
}
