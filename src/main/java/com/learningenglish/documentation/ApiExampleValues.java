package com.learningenglish.documentation;

import java.util.*;
import io.swagger.v3.oas.models.media.Schema;

/** Fictional examples; never reads account records, configuration secrets or production data. */
final class ApiExampleValues {
    private ApiExampleValues() { }
    static final String UUID_VALUE="11111111-1111-4111-8111-111111111111";
    // Fictional JWT with an invalid signature; never use as an actual credential.
    static final String JWT_EXAMPLE="eyJhbGciOiJIUzI1NiIsInR5cCI6IkpXVCJ9.eyJpc3MiOiJiZS1sZWFybmluZy1lbmdsaXNoIiwiYXVkIjoiYmUtbGVhcm5pbmctZW5nbGlzaC1hcGkiLCJzdWIiOiIxMTExMTExMS0xMTExLTQxMTEtODExMS0xMTExMTExMTExMTEiLCJlbWFpbCI6Im1haUBleGFtcGxlLmNvbSIsInJvbGVzIjpbIkxFQVJORVIiXSwiaWF0IjoxODk0MDIzMDAwLCJleHAiOjE4OTY2MTUwMDAsImp0aSI6IjIyMjIyMjIyLTIyMjItNDIyMi04MjIyLTIyMjIyMjIyMjIyMiJ9.AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA";
    static final String AT="2030-01-07T13:30:00Z";
    static Map<String,Object> answer() { return Map.of("optionId","b"); }
    static Object value(Schema<?> schema,Map<String,Schema> schemas,String field,int depth) {
        if(schema==null || depth>24) { return null; }
        if(schema.getExample()!=null) { return schema.getExample(); }
        if(schema.get$ref()!=null) {
            String name=schema.get$ref().substring(schema.get$ref().lastIndexOf('/')+1);
            Object known=known(name);if(known!=null) { return known; }
            return value(schemas.get(name),schemas,name,depth+1);
        }
        if(schema.getEnum()!=null && !schema.getEnum().isEmpty()) {
            if(field.equals("type")&&schema.getEnum().contains("SINGLE_CHOICE")) { return "SINGLE_CHOICE"; }
            if(field.equals("outcome")&&schema.getEnum().contains("WRONG")) { return "WRONG"; }
            if(field.equals("area")&&schema.getEnum().contains("GRAMMAR")) { return "GRAMMAR"; }
            return schema.getEnum().contains("B2")?"B2":schema.getEnum().get(0);
        }
        String type=schema.getType();
        if(type==null && schema.getTypes()!=null && !schema.getTypes().isEmpty()) { type=schema.getTypes().stream().filter(t->!t.equals("null")).findFirst().orElse("object"); }
        if(schema.getProperties()!=null) {
            Map<String,Object> result=new LinkedHashMap<>();
            schema.getProperties().forEach((name,child)->result.put(name,value(child,schemas,name,depth+1)));
            return result;
        }
        if("array".equals(type) || schema.getItems()!=null) {
            if(Set.of("tileIds","correctEvidenceIds","acceptedOrders","acceptedText","activities","mistakes").contains(field)) { return List.of(); }
            Object child=value(schema.getItems(),schemas,field,depth+1);
            return child==null?List.of():List.of(child);
        }
        if("integer".equals(type) || "number".equals(type)) {
            long n=Set.of("page","wrong","assistedCorrect").contains(field)?0:1;
            if(field.equals("questionCount")) { n=3; }
            if(field.equals("secondsPerQuestion")) { n=20; }
            if(field.equals("maxPlayers")) { n=4; }
            if(schema.getMinimum()!=null) { n=Math.max(n,schema.getMinimum().longValue()); }
            if(schema.getMaximum()!=null) { n=Math.min(n,schema.getMaximum().longValue()); }
            return n;
        }
        if("boolean".equals(type)) { return !Set.of("correct","answerCorrect","hintUsed","graded","reviewQueued").contains(field); }
        if("object".equals(type)) { return Map.of(); }
        if("uuid".equals(schema.getFormat()) || field.endsWith("Id") && !Set.of("optionId","segmentId","evidenceId").contains(field)) { return UUID_VALUE; }
        if("date-time".equals(schema.getFormat()) || field.endsWith("At") || field.equals("serverTime") || field.equals("deadline")) { return AT; }
        return switch(field) {
            case "email" -> "mai@example.com";
            case "password" -> "ExamplePass123!";
            case "displayName","telegramUsername" -> "Mai";
            case "botUsername" -> "learning_english_demo_bot";
            case "token" -> "example-csrf-token-refresh-after-login";
            case "headerName" -> "X-CSRF-TOKEN";
            case "X-CSRF-TOKEN" -> "example-csrf-token";
            case "time" -> "20:30:00";
            case "timezone" -> "Asia/Ho_Chi_Minh";
            case "code" -> "ABCDEF0123456789";
            case "status","sessionStatus" -> "COMPLETED";
            case "source" -> "TELEGRAM";
            case "state" -> "DUE";
            case "deepLink" -> "https://t.me/learning_english_demo_bot?start=EXAMPLE_REDACTED_LINK_TOKEN";
            case "audioUrl" -> "https://media.example.com/lesson.mp3";
            case "text" -> "Choose the correct answer.";
            case "topic","key","topicKey" -> "daily-life";
            case "id","optionId" -> "a";
            case "outcome" -> "WRONG";
            default -> "Example "+field;
        };
    }
    private static Object known(String name) {
        Object curated=curated(name);if(curated!=null) { return curated; }
        if(name.equals("LearningAnswer")) { return answer(); }
        if(name.equals("Prompt")) { return Map.of("instruction","Choose one option.","text","She ___ a decision yesterday.",
                "context","Past simple.","options",List.of(Map.of("id","a","text","made"),Map.of("id","b","text","make")),
                "tiles",List.of(),"sentences",List.of(),"errorSegments",List.of()); }
        if(name.equals("TelegramScheduleRequest")) { return object("daysOfWeek",List.of("MONDAY","TUESDAY","WEDNESDAY","THURSDAY","FRIDAY"),
                "time","07:00:00","times",List.of("07:00:00","20:30:00"),"timezone","Asia/Ho_Chi_Minh","area","GRAMMAR","level","B2","purpose","NEW_LEARNING","questionCount",3,"enabled",true,"reminderMinutes",120,"quietFrom","22:00:00","quietTo","06:30:00"); }
        if(name.equals("LearningPreferencesRequest")) { return Map.of("defaultLevel","B2","areaLevels",Map.of("READING","C1")); }
        if(name.equals("TelegramUpdate")) { return Map.of("update_id",10001,"message",Map.of("message_id",9001,"from",Map.of("id",123456789,"is_bot",false,"username","mai_demo"),
                "chat",Map.of("id",123456789,"type","private"),"text","B","reply_to_message",Map.of("message_id",8001))); }
        if(name.equals("ReviewInboxHistory")) { return object("id",UUID_VALUE,"source","TELEGRAM","questionVersionId",UUID_VALUE,"occurredAt",AT,
                "outcome","WRONG","hintUsed",false,"nextDueAt","2030-01-07T13:45:00Z","answer",answer(),"feedback",Map.of("correctOptionIds",List.of("a"),"explanation","Use past simple."),"prompt",known("Prompt")); }
        return null;
    }
    private static Object authExample(Object account,String next) {
        return object("account",account,"nextStep",next,"accessToken",JWT_EXAMPLE,"tokenType","Bearer","expiresIn",2592000,"expiresAt","2030-02-06T13:30:00Z");
    }
    static Map<String,Object> object(Object... values) {
        Map<String,Object> result=new LinkedHashMap<>();for(int i=0;i<values.length;i+=2) { result.put((String)values[i],values[i+1]); }return result;
    }
    static Object response(String path,Schema<?> schema,Map<String,Schema> schemas) {
        Object value=value(schema,schemas,"response",0);
        if(path.equals("/api/admin/accounts") || path.equals("/api/auth/admin/bootstrap")) {
            @SuppressWarnings("unchecked") Map<String,Object> account=new LinkedHashMap<>((Map<String,Object>)curated("AccountResponse"));
            account.put("roles",List.of("ADMIN","LEARNER"));return account;
        }
        if(path.equals("/api/telegram/schedule/pause")) {
            @SuppressWarnings("unchecked") Map<String,Object> settings=(Map<String,Object>)curated("TelegramSettings");
            @SuppressWarnings("unchecked") Map<String,Object> schedule=(Map<String,Object>)settings.get("schedule");schedule.put("enabled",false);schedule.put("nextRunAt",null);return settings;
        }
        if(path.equals("/api/auth/register")) {
            return authExample(object("id",UUID_VALUE,"email","mai@example.com","defaultLevel",null,"areaLevels",Map.of(),"effectiveLevels",Map.of(),"levelConfigured",false,"roles",List.of("LEARNER"),"avatar",null),"SELECT_LEVEL");
        }
        if(path.equals("/api/matches/rooms/{id}/start")||path.equals("/api/matches/rooms/join")||path.endsWith("/ready")) {
            @SuppressWarnings("unchecked") Map<String,Object> room=new LinkedHashMap<>((Map<String,Object>)curated("MatchRoom"));
            boolean started=path.endsWith("/start"),joining=path.endsWith("/join");
            room.put("players",List.of(object("playerId",UUID_VALUE,"displayName","Mai","ready",started||path.endsWith("/ready"),"host",true),
                    object("playerId","22222222-2222-4222-8222-222222222222","displayName","Nam","ready",started,"host",false)));
            if(joining) { room.put("host",false);room.put("selfPlayerId","22222222-2222-4222-8222-222222222222"); }
            if(started) { room.put("status","RUNNING");room.put("currentQuestion",curated("MatchQuestion"));room.put("questionOpenedAt",AT);room.put("deadline","2030-01-07T13:30:20Z"); }
            return room;
        }
        return value;
    }
    static Object curated(String name) {
        return switch(name) {
            case "AccountResponse" -> object("id",UUID_VALUE,"email","mai@example.com","defaultLevel","B2","areaLevels",Map.of("READING","C1"),
                    "effectiveLevels",Map.of("VOCABULARY","B2","GRAMMAR","B2","PRONUNCIATION","B2","READING","C1","LISTENING","B2"),"levelConfigured",true,"roles",List.of("LEARNER"),"avatar","FOX");
            case "AuthenticationResponse" -> authExample(curated("AccountResponse"),"TODAY");
            case "LoginRequest" -> object("email","mai@example.com","password","ExamplePass123!","returnTo","TODAY");
            case "LearningOptionsResponse" -> object("learningLevels",List.of("B1","B2","C1","C2"),"studyAreas",List.of("VOCABULARY","GRAMMAR","PRONUNCIATION","READING","LISTENING"));
            case "LearningFeedback" -> object("correctOptionIds",List.of("a"),"acceptedText",List.of(),"acceptedOrders",List.of(),"correctEvidenceIds",List.of(),
                    "errorSegmentId",null,"explanation","Use made, the past simple of make.","example","She made a decision yesterday.","transcript",null);
            case "LearningQuestionView" -> object("position",1,"questionVersionId",UUID_VALUE,"type","SINGLE_CHOICE","prompt",known("Prompt"),"submission",null);
            case "LearningProgress" -> object("status","IN_PROGRESS","answeredQuestions",0,"totalQuestions",1,"currentPosition",1);
            case "LearningLessonSummary" -> object("id",UUID_VALUE,"title","Past simple decisions","objective","Choose the correct past tense.","example","She made a decision.",
                    "topicKey","daily-life","area","GRAMMAR","level","B2","questionCount",1,"status","NOT_STARTED","latestAttemptId",null,"estimatedMinutes",6,"hasTheory",true);
            case "LearningTopicProgress" -> object("key","tenses","title","Thì của động từ","lessons",6,"completedLessons",2,"inProgress",false,"gradedAnswers",20,"correctAnswers",16);
            case "LearningTopicOutline" -> object("area","GRAMMAR","selectedLevel","B2","topics",List.of(curated("LearningTopicProgress")));
            case "LearningRecommendation" -> object("kind","PRACTISE_AGAIN","area","GRAMMAR","level","B2","lessonId",UUID_VALUE,"lessonTitle","Mixed conditionals","topicTitle","Câu điều kiện và điều ước",
                    "attemptId",null,"answeredQuestions",null,"totalQuestions",null,"gradedAnswers",10,"correctAnswers",4,"dueItems",null,"lastPractisedAt",null);
            case "LearningRecommendations" -> object("items",List.of(curated("LearningRecommendation")));
            case "LearningTheory" -> object("points",List.of(object("title","Cách dùng","body","Quá khứ đơn nói về việc đã kết thúc.")),"examples",List.of(object("english","She made a decision.","vietnamese","Cô ấy đã đưa ra quyết định.")),
                    "pitfalls",List.of(object("wrong","She maked it.","right","She made it.","reason","Make là động từ bất quy tắc.")),"words",List.of(object("term","decision","ipa",null,"meaning","quyết định")));
            case "LearningLessonTheory" -> object("lessonId",UUID_VALUE,"theory",curated("LearningTheory"),"sources",List.of(object("title","Sample story","credit","Example publisher","url","https://example.com/story")));
            case "LearningNoteRequest" -> object("body","knee-jerk: phản ứng tức thì");
            case "LearningNote" -> object("lessonId",UUID_VALUE,"body","knee-jerk: phản ứng tức thì","updatedAt",AT);
            case "LearningTopic" -> object("key","daily-life","title","Daily life");
            case "LearningCatalog" -> object("area","GRAMMAR","selectedLevel","B2","topics",List.of(curated("LearningTopic")),"items",List.of(curated("LearningLessonSummary")),"page",0,"size",20,"totalElements",1,"totalPages",1);
            case "LearningOverview" -> object("levels",List.of(object("area","GRAMMAR","level","B2","lessons",12,"completedLessons",3)));
            case "LearningAttemptHistory" -> object("items",List.of(object("id",1,"lessonId",UUID_VALUE,"lessonTitle","Past simple decisions","area","GRAMMAR","level","B2","startedAt",AT,
                    "status","COMPLETED","answeredQuestions",5,"totalQuestions",5,"gradedQuestions",5,"correctAnswers",4)),"page",0,"size",20,"totalElements",1);
            case "LearningAttemptView" -> object("id",1,"lessonId",UUID_VALUE,"lessonTitle","Past simple decisions","area","GRAMMAR","level","B2","startedAt",AT,
                    "progress",curated("LearningProgress"),"currentQuestion",curated("LearningQuestionView"),"answers",List.of());
            case "LearningSubmissionResult" -> object("requestId",UUID_VALUE,"attemptId",1,"position",1,"questionVersionId",UUID_VALUE,"answer",answer(),"submittedAt",AT,
                    "graded",true,"correct",false,"answerCorrect",false,"evidenceCorrect",null,"segmentCorrect",null,"feedback",curated("LearningFeedback"),"reviewQueued",true,
                    "progress",object("status","COMPLETED","answeredQuestions",1,"totalQuestions",1,"currentPosition",null));
            case "LearningLessonResult" -> object("attemptId",1,"lessonId",UUID_VALUE,"lessonTitle","Past simple decisions","totalQuestions",1,"gradedQuestions",1,"correctAnswers",0,
                    "mistakes",List.of(curated("LearningSubmissionResult")),"activities",List.of(),"answers",List.of(curated("LearningSubmissionResult")));
            case "ReviewQuestion" -> object("position",1,"reviewItemId",UUID_VALUE,"questionVersionId",UUID_VALUE,"lessonId",UUID_VALUE,"type","SINGLE_CHOICE","prompt",known("Prompt"),"hintAvailable",true,"hintUsed",false,"hint",null);
            case "ReviewSession" -> object("id",1,"startedAt",AT,"totalCount",1,"answeredCount",0,"status","IN_PROGRESS","currentQuestion",curated("ReviewQuestion"),"answers",List.of());
            case "ReviewResult" -> object("requestId",UUID_VALUE,"sessionId",1,"position",1,"reviewItemId",UUID_VALUE,"questionVersionId",UUID_VALUE,"lessonId",UUID_VALUE,"answer",answer(),"submittedAt",AT,
                    "correct",false,"hintUsed",false,"outcome","WRONG","feedback",curated("LearningFeedback"),"nextDueAt","2030-01-07T13:45:00Z","answeredCount",1,"sessionStatus","COMPLETED");
            case "ReviewSummary" -> object("sessionId",1,"reviewedItems",1,"independentCorrect",0,"assistedCorrect",0,"wrong",1,"answers",List.of(curated("ReviewResult")),
                    "prompts",List.of(curated("ReviewAnsweredPrompt")));
            case "ReviewAnsweredPrompt" -> object("position",1,"prompt",known("Prompt"));
            case "ReviewHint" -> object("position",1,"hint","The event happened yesterday. Use past simple.","hintUsed",true);
            case "ReviewInboxDueSummary" -> object("totalItems",1,"dueItems",1,"nextDueAt",null,"state","DUE","serverTime",AT);
            case "ReviewInboxItem" -> object("id",UUID_VALUE,"knowledgeKey","past-simple-make","knowledgeTitle","Past simple of make","area","GRAMMAR","level","B2","lessonId",UUID_VALUE,
                    "questionVersionId",UUID_VALUE,"lastSubmissionId",UUID_VALUE,"firstWrongAt",AT,"lastWrongAt",AT,"dueAt",AT,"wrongCount",2,"source","WEB_LESSON","due",true,"correctStreak",0);
            case "ReviewInboxInbox" -> object("items",List.of(curated("ReviewInboxItem")),"page",0,"size",20,"totalElements",1,"totalPages",1);
            case "ReviewInboxHistoryPage" -> object("items",List.of(known("ReviewInboxHistory")),"page",0,"size",20,"totalElements",1);
            case "MatchConfig" -> object("area","GRAMMAR","level","B2","questionCount",1,"secondsPerQuestion",20,"maxPlayers",4);
            case "MatchRoom" -> object("id",UUID_VALUE,"code","ABCDEF0123456789","status","WAITING","config",curated("MatchConfig"),
                    "players",List.of(object("playerId",UUID_VALUE,"displayName","Mai","ready",false,"host",true)),"selfPlayerId",UUID_VALUE,"host",true,"serverTime",AT,
                    "questionOpenedAt",null,"deadline",null,"currentQuestion",null,"ownSubmission",null);
            case "MatchReceipt" -> object("requestId",UUID_VALUE,"roomId",UUID_VALUE,"position",1,"acceptedAt",AT,"submitted",true);
            case "MatchQuestion" -> object("position",1,"questionVersionId",UUID_VALUE,"type","SINGLE_CHOICE","prompt",known("Prompt"));
            case "MatchLeaderboard" -> object("roomId",UUID_VALUE,"leaderboard",List.of(object("rank",1,"displayName","Mai","score",1,"correctAnswers",1,"correctTimeMillis",1500),
                    object("rank",2,"displayName","Nam","score",0,"correctAnswers",0,"correctTimeMillis",0)));
            case "MatchMyResult" -> object("roomId",UUID_VALUE,"rank",2,"score",0,"correctTimeMillis",0,"mistakes",List.of(object("position",1,"questionVersionId",UUID_VALUE,"type","SINGLE_CHOICE",
                    "prompt",known("Prompt"),"status","WRONG","answer",answer(),"feedback",curated("LearningFeedback"))));
            case "TelegramSettings" -> object("available",true,"linked",true,"botUsername","learning_english_demo_bot","telegramUsername","mai_demo","linkedAt",AT,
                    "schedule",object("daysOfWeek",List.of("MONDAY","TUESDAY","WEDNESDAY","THURSDAY","FRIDAY"),"time","07:00:00","times",List.of("07:00:00","20:30:00"),"timezone","Asia/Ho_Chi_Minh","area","GRAMMAR","level","B2","purpose","NEW_LEARNING","questionCount",3,"enabled",true,"reminderMinutes",120,"quietFrom","22:00:00","quietTo","06:30:00","nextRunAt",AT));
            case "TelegramItemResult" -> object("position",1,"questionVersionId",UUID_VALUE,"answer",answer(),"correct",false,"feedback",curated("LearningFeedback"),"expectedAnswer","A (made)","nextDueAt",AT);
            case "TelegramResult" -> object("totalQuestions",1,"correctAnswers",0,"submittedAt",AT,"answers",List.of(curated("TelegramItemResult")));
            case "TelegramDeliveryView" -> object("id",UUID_VALUE,"purpose","NEW_LEARNING","status","GRADED","reason",null,"scheduledAt",AT,"createdAt",AT,"gradedAt",AT,"result",curated("TelegramResult"));
            case "TelegramStatistics" -> object("timezone","Asia/Ho_Chi_Minh","gradedDeliveries",12,"answeredQuestions",36,"correctAnswers",27,"currentStreakDays",4,"longestStreakDays",6,"practisedToday",true,
                    "lastSevenDays",List.of(object("date","2030-01-07","questions",3,"correct",2)));
            case "TelegramWebhookAck" -> object("ok",true);
            case "TelegramHistory" -> object("items",List.of(curated("TelegramDeliveryView")),"page",0,"size",20,"totalElements",1);
            case "ReferenceItemRequest" -> object("name","Sample");
            case "ReferenceItemResponse" -> object("id",1,"name","Sample");
            default -> null;
        };
    }
}
