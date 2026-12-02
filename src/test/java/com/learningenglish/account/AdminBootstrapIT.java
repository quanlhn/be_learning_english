package com.learningenglish.account;

import java.util.*;
import java.util.concurrent.*;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import static org.assertj.core.api.Assertions.*;

@SpringBootTest(properties={"spring.datasource.url=jdbc:h2:mem:admin-bootstrap-only;MODE=PostgreSQL;DB_CLOSE_DELAY=-1","app.auth.admin-bootstrap-secret=test-only-bootstrap-secret-with-32-characters","app.shadowing.worker-enabled=false","app.matches.scheduling-enabled=false","app.telegram.worker-enabled=false"})
@ActiveProfiles("test")
class AdminBootstrapIT {
    @Autowired AdminAccountService service;
    @Autowired JdbcTemplate jdbc;
    @Test void onlyOneFirstAdminCanBeCreatedAndWrongSecretNeverCreatesAnAccount() throws Exception {
        assertThatThrownBy(()->service.bootstrap("wrong",new RegistrationRequest("wrong@example.com","test-password-123"))).isInstanceOf(org.springframework.web.server.ResponseStatusException.class);
        var pool=Executors.newFixedThreadPool(2);
        try {
            var tasks=List.of(pool.submit(()->attempt("first-a@example.com")),pool.submit(()->attempt("first-b@example.com")));
            assertThat(tasks.get(0).get(10,TimeUnit.SECONDS)+tasks.get(1).get(10,TimeUnit.SECONDS)).isEqualTo(1);
        } finally { pool.shutdownNow(); }
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM account_role WHERE role='ADMIN'",Integer.class)).isEqualTo(1);
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM learner_account WHERE email='wrong@example.com'",Integer.class)).isZero();
    }
    private int attempt(String email) {
        try { service.bootstrap("test-only-bootstrap-secret-with-32-characters",new RegistrationRequest(email,"test-password-123"));return 1; }
        catch(org.springframework.web.server.ResponseStatusException expected) { return 0; }
    }
}
