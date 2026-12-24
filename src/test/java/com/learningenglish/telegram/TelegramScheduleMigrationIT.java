package com.learningenglish.telegram;

import java.util.*;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import static org.assertj.core.api.Assertions.*;

/** V17 replaces two columns, so existing rows must survive. Uses PostgreSQL when TEST_DB_URL points to it, in a schema of its own. */
class TelegramScheduleMigrationIT {
    static final String SCHEMA="upgrade_v17_"+UUID.randomUUID().toString().substring(0,8);
    static DriverManagerDataSource database() {
        String url=System.getenv("TEST_DB_URL");
        if(url==null || !url.startsWith("jdbc:postgresql:")) { return new DriverManagerDataSource("jdbc:h2:mem:"+SCHEMA+";MODE=PostgreSQL;DB_CLOSE_DELAY=-1;INIT=CREATE SCHEMA IF NOT EXISTS \""+SCHEMA+"\"\\;SET SCHEMA \""+SCHEMA+"\"","sa",""); }
        return new DriverManagerDataSource(url+(url.contains("?")?"&":"?")+"currentSchema="+SCHEMA,System.getenv("TEST_DB_USERNAME"),System.getenv("TEST_DB_PASSWORD"));
    }
    static Flyway flyway(DriverManagerDataSource ds,String target) { return Flyway.configure().dataSource(ds).schemas(SCHEMA).locations("classpath:db/migration").target(target).load(); }

    @Test void keepsSchedulesLessonsAndQueuedMessages() {
        var ds=database();var jdbc=new JdbcTemplate(ds);flyway(ds,"16").migrate();
        Map<UUID,Integer> owners=new LinkedHashMap<>();for(int count:List.of(1,3,4,5)) { owners.put(UUID.randomUUID(),count); }
        owners.forEach((owner,count)->{
            jdbc.update("INSERT INTO learner_account(id,email,password_hash,created_at,version) VALUES (?,?,'test-only-hash',CURRENT_TIMESTAMP,0)",owner,owner+"@example.com");
            jdbc.update("INSERT INTO telegram_schedule(account_id,days,local_time,zone_id,area,english_level,purpose,question_count,enabled,next_run_at) VALUES (?,'MONDAY,SUNDAY','20:30','Asia/Ho_Chi_Minh','GRAMMAR','B2','REVIEW',?,TRUE,CURRENT_TIMESTAMP)",owner,count);
        });
        UUID owner=owners.keySet().iterator().next(),lesson=UUID.randomUUID();
        jdbc.update("INSERT INTO telegram_delivery(id,account_id,generation,chat_id,scheduled_at,created_at,purpose,status,questions_json) VALUES (?,?,?,42,CURRENT_TIMESTAMP,CURRENT_TIMESTAMP,'REVIEW','SENT','{}')",lesson,owner,UUID.randomUUID());
        for(String method:List.of("sendMessage","sendAudio")) {
            jdbc.update("INSERT INTO telegram_outgoing(id,account_id,delivery_id,chat_id,method,content,status,available_at,message_id) VALUES (?,?,?,42,?,'x','SENT',CURRENT_TIMESTAMP,?)",UUID.randomUUID(),owner,lesson,method,method.length());
        }
        var upgraded=flyway(ds,"latest");upgraded.migrate();assertThat(upgraded.validateWithResult().validationSuccessful).isTrue();
        owners.forEach((id,count)->{
            var row=jdbc.queryForMap("SELECT question_count,local_time,reminder_minutes,quiet_from,quiet_to,enabled FROM telegram_schedule WHERE account_id=?",id);
            assertThat(row).containsEntry("question_count",count).containsEntry("local_time","20:30").containsEntry("reminder_minutes",null).containsEntry("quiet_from",null).containsEntry("enabled",true);
        });
        assertThat(jdbc.queryForList("SELECT method FROM telegram_outgoing",String.class)).containsExactlyInAnyOrder("sendMessage","sendAudio");
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM telegram_delivery WHERE remind_at IS NULL",Integer.class)).isEqualTo(1);
        jdbc.update("UPDATE telegram_schedule SET question_count=10,local_time='01:00,02:00,03:00,04:00,05:00,06:00',reminder_minutes=720,quiet_from='22:00',quiet_to='00:30' WHERE account_id=?",owner);
        jdbc.update("UPDATE telegram_outgoing SET method='editMessageReplyMarkup' WHERE method='sendAudio'");
        for(String bad:List.of("telegram_schedule SET question_count=0","telegram_schedule SET question_count=11","telegram_schedule SET question_count=NULL","telegram_schedule SET reminder_minutes=29","telegram_schedule SET quiet_to=NULL,quiet_from='22:00'",
                "telegram_schedule SET quiet_from='22:00',quiet_to='22:00'","telegram_outgoing SET method='deleteMessage'","telegram_outgoing SET method=NULL")) {
            assertThatThrownBy(()->jdbc.update("UPDATE "+bad)).describedAs(bad).isInstanceOf(DataIntegrityViolationException.class);
        }
    }
}
