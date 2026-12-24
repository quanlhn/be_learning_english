-- 1 to 10 questions per run.
ALTER TABLE telegram_schedule ADD COLUMN question_count_new INTEGER;
UPDATE telegram_schedule SET question_count_new = question_count;
ALTER TABLE telegram_schedule ALTER COLUMN question_count_new SET NOT NULL;
ALTER TABLE telegram_schedule DROP COLUMN question_count;
ALTER TABLE telegram_schedule RENAME COLUMN question_count_new TO question_count;
ALTER TABLE telegram_schedule ADD CONSTRAINT ck_telegram_schedule_questions CHECK (question_count BETWEEN 1 AND 10);

-- Up to 6 comma-separated times, for example 07:00,12:30,20:30. Existing single times stay valid.
ALTER TABLE telegram_schedule ALTER COLUMN local_time SET DATA TYPE VARCHAR(60);

-- One reminder per lesson, and hours without messages. NULL means off.
ALTER TABLE telegram_schedule ADD COLUMN reminder_minutes INTEGER;
ALTER TABLE telegram_schedule ADD CONSTRAINT ck_telegram_schedule_reminder
    CHECK (reminder_minutes IS NULL OR reminder_minutes BETWEEN 30 AND 720);
ALTER TABLE telegram_schedule ADD COLUMN quiet_from VARCHAR(5);
ALTER TABLE telegram_schedule ADD COLUMN quiet_to VARCHAR(5);
ALTER TABLE telegram_schedule ADD CONSTRAINT ck_telegram_schedule_quiet
    CHECK ((quiet_from IS NULL AND quiet_to IS NULL) OR (quiet_from IS NOT NULL AND quiet_to IS NOT NULL AND quiet_from <> quiet_to));
ALTER TABLE telegram_delivery ADD COLUMN remind_at TIMESTAMP WITH TIME ZONE;
CREATE INDEX ix_telegram_delivery_remind ON telegram_delivery(remind_at);

-- Editing the buttons of a sent message.
ALTER TABLE telegram_outgoing ADD COLUMN method_new VARCHAR(32);
UPDATE telegram_outgoing SET method_new = method;
ALTER TABLE telegram_outgoing ALTER COLUMN method_new SET NOT NULL;
ALTER TABLE telegram_outgoing DROP COLUMN method;
ALTER TABLE telegram_outgoing RENAME COLUMN method_new TO method;
ALTER TABLE telegram_outgoing ADD CONSTRAINT ck_telegram_outgoing_method
    CHECK (method IN ('sendMessage','sendAudio','editMessageReplyMarkup'));

-- Lookups that scan the table today.
CREATE INDEX ix_telegram_outgoing_delivery ON telegram_outgoing(delivery_id);
CREATE INDEX ix_telegram_outgoing_owner ON telegram_outgoing(account_id, available_at);
