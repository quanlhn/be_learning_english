CREATE TABLE account_role (
    account_id UUID NOT NULL REFERENCES learner_account(id),
    role VARCHAR(20) NOT NULL CHECK(role IN ('LEARNER','ADMIN')),
    PRIMARY KEY(account_id,role)
);
INSERT INTO account_role(account_id,role) SELECT id,'LEARNER' FROM learner_account;
CREATE TABLE admin_bootstrap_guard(id INTEGER PRIMARY KEY CHECK(id=1));
INSERT INTO admin_bootstrap_guard(id) VALUES(1);
