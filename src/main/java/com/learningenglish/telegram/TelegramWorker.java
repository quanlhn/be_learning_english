package com.learningenglish.telegram;

import org.slf4j.*;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
@ConditionalOnProperty(name="app.telegram.worker-enabled",havingValue="true",matchIfMissing=true)
public class TelegramWorker {
    private static final Logger LOG=LoggerFactory.getLogger(TelegramWorker.class);
    private final TelegramService service;
    private final TelegramQueue queue;
    private final TelegramGateway gateway;
    public TelegramWorker(TelegramService service,TelegramQueue queue,TelegramGateway gateway) { this.service=service;this.queue=queue;this.gateway=gateway; }
    @Scheduled(fixedDelayString="${app.telegram.tick-delay:1000}")
    public void tick() {
        for(var owner:service.dueOwners()) {
            try { service.prepare(owner); }
            catch(RuntimeException failure) { LOG.warn("Telegram schedule preparation deferred; inspect content/configuration privately."); }
        }
        // After the lessons: one that was just sent again needs no reminder yet.
        for(var owner:service.dueReminders()) {
            try { service.remind(owner); }
            catch(RuntimeException failure) { LOG.warn("Telegram reminder deferred; inspect content/configuration privately."); }
        }
        flush();
    }
    public void flush() {
        for(int i=0;i<50;i++) {
            var command=queue.claim();if(command.isEmpty()) { return; }
            var c=command.get();Long message=null;TelegramGateway.SendFailure failure=null;
            try { message=gateway.send(c.method(),c.chatId(),c.content()); }
            catch(TelegramGateway.SendFailure known) { failure=known; }
            catch(RuntimeException unknown) { failure=new TelegramGateway.SendFailure("TRANSPORT_UNKNOWN",null,true); }
            queue.acknowledge(c.id(),message,failure);
        }
    }
}
