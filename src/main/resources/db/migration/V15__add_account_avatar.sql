-- NULL means the learner has not chosen one; clients then derive a stable default.
ALTER TABLE learner_account ADD COLUMN avatar VARCHAR(20);
ALTER TABLE learner_account ADD CONSTRAINT ck_account_avatar
    CHECK (avatar IN ('FOX','OWL','CAT','BEAR','FROG','RABBIT','PENGUIN','WHALE'));
