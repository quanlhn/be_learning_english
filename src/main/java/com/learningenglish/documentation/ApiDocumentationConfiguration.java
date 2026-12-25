package com.learningenglish.documentation;

import java.util.*;
import io.swagger.v3.oas.models.*;
import io.swagger.v3.oas.models.examples.Example;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.media.*;
import io.swagger.v3.oas.models.parameters.Parameter;
import io.swagger.v3.oas.models.responses.*;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import org.springdoc.core.customizers.OpenApiCustomizer;
import org.springframework.context.annotation.*;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;

@Configuration(proxyBeanMethods=false)
public class ApiDocumentationConfiguration {
    @Bean @Order(Ordered.LOWEST_PRECEDENCE)
    OpenApiCustomizer completeApiDocumentation() {
        return api->{
            api.info(new Info().title("Learning English API — flows 01–05").version("1.0.0")
                    .description("Register/login return an HS256-signed JWT access token containing sub (account UUID), email, roles (LEARNER and optionally ADMIN), iss, aud, iat, exp and jti. Send Authorization: Bearer <accessToken> on protected APIs. Payload is readable, not encrypted; never contains passwords. No cookie, CSRF or refresh token. Default expiry 30 days; logout revokes the current token. User claims are a snapshot at issuance; read /api/accounts/me for the current profile. Telegram webhook uses its separate secret header. All examples are fictional. Times are UTC unless a schedule timezone is specified. Import docs/swagger.json into Swagger Editor or Postman."));
            api.servers(List.of(new io.swagger.v3.oas.models.servers.Server().url("http://127.0.0.1:8080").description("Local; configure PostgreSQL and local profile")));
            if(api.getPaths().get("/actuator/health")==null) { api.path("/actuator/health",new PathItem().get(new Operation().operationId("health").summary("Application health")
                    .security(List.of()).responses(new ApiResponses().addApiResponse("200",new ApiResponse().description("Healthy").content(new Content().addMediaType("application/json",new MediaType().schema(new ObjectSchema().addProperty("status",new StringSchema())).example(Map.of("status","UP")))))
                            .addApiResponse("503",new ApiResponse().description("Unhealthy").content(new Content().addMediaType("application/json",new MediaType().example(Map.of("status","DOWN")))))))); }
            Map<String,Schema> schemas=api.getComponents().getSchemas();
            api.getPaths().forEach((path,item)->item.readOperationsMap().forEach((method,operation)->{
                if(!path.startsWith("/api/") && !path.equals("/actuator/health")) { return; }
                boolean webhook=path.equals("/api/telegram/webhook"),unsafe=Set.of(PathItem.HttpMethod.POST,PathItem.HttpMethod.PUT,PathItem.HttpMethod.PATCH,PathItem.HttpMethod.DELETE).contains(method);
                boolean publicRoute=Set.of("/api/auth/register","/api/auth/login","/api/auth/csrf","/api/auth/admin/bootstrap","/actuator/health").contains(path) || webhook;
                operation.setTags(List.of(path.contains("/reference/")?"Reference (optional profile)":path.contains("/telegram/")?"05 Telegram":path.contains("/matches/")?"04 Matches":path.contains("/review/")?"03 Review":path.contains("/learning/")?"02 Learning":path.contains("/auth/")||path.contains("/accounts/")?"01 Account":"Health"));
                if(path.contains("/reference/")) { operation.addExtension("x-required-profiles",List.of("Maven reference","Spring reference & !prod")); }
                ApiOperationDescriptions.describe(method.name()+" "+path,operation);
                if(path.startsWith("/api/shadowing/")) { operation.setTags(List.of("02 Shadowing")); }
                if(path.startsWith("/api/speech/") || path.startsWith("/api/listening/")) { operation.setTags(List.of("02 Listening and speaking")); }
                if(path.startsWith("/api/admin/") || path.equals("/api/auth/admin/bootstrap")) { operation.setTags(List.of("Admin")); }
                if(!publicRoute) { operation.setSecurity(List.of(new SecurityRequirement().addList("bearerAuth"))); }
                if(publicRoute && !webhook) { operation.setSecurity(List.of()); }
                if(webhook) { operation.setSecurity(List.of(new SecurityRequirement().addList("telegramWebhook"))); }
                if(operation.getParameters()!=null) { for(Parameter parameter:operation.getParameters()) {
                    if(parameter.getSchema()!=null) { parameter.setExample(ApiExampleValues.value(parameter.getSchema(),schemas,parameter.getName(),0)); }
                } }
                Map<String,Object> request=new LinkedHashMap<>();request.put("method",method.name());request.put("path",path);
                if(path.equals("/api/auth/admin/bootstrap")) { request.put("headers",Map.of("X-Admin-Bootstrap-Secret","EXAMPLE_ONLY_SEPARATE_RANDOM_BOOTSTRAP_SECRET")); }
                if(webhook) { request.put("headers",Map.of("X-Telegram-Bot-Api-Secret-Token","EXAMPLE_SERVER_SECRET_NEVER_COMMIT_REAL_VALUE")); }
                else if(!publicRoute) { request.put("headers",Map.of("Authorization","Bearer "+ApiExampleValues.JWT_EXAMPLE)); }
                if(operation.getRequestBody()!=null && operation.getRequestBody().getContent()!=null) {
                    operation.getRequestBody().getContent().forEach((type,media)->{
                        Object value=ApiExampleValues.value(media.getSchema(),schemas,"request",0);
                        media.addExamples("request",new Example().summary("Representative request").value(value));request.put("body",value);
                        if(path.endsWith("/submissions")||path.endsWith("/responses")||path.endsWith("/answers")) { answerExamples(media,path); }
                        if(webhook) { media.addExamples("start",new Example().summary("One-time link issued by the web account").value(Map.of("update_id",10002,"message",Map.of("message_id",9002,"from",Map.of("id",123456789,"is_bot",false),"chat",Map.of("id",123456789,"type","private"),"text","/start "+"A".repeat(43)))));
                            media.addExamples("button",new Example().summary("Tapped answer button; the response body answers the callback query").value(Map.of("update_id",10003,"callback_query",Map.of("id","4382bfdwdsb323b2d9","from",Map.of("id",123456789,"is_bot",false),
                                    "message",Map.of("message_id",8001,"chat",Map.of("id",123456789,"type","private")),"data","a:EREREREREREREREREREREQ:1:1")))); }
                    });
                }
                if(operation.getParameters()!=null) {
                    String examplePath=path;Map<String,Object> query=new LinkedHashMap<>();
                    for(Parameter p:operation.getParameters()) {
                        if("path".equals(p.getIn())) { examplePath=examplePath.replace("{"+p.getName()+"}",String.valueOf(p.getExample())); }
                        if("query".equals(p.getIn())) { query.put(p.getName(),p.getExample()); }
                    }
                    request.put("path",examplePath);if(!query.isEmpty()) { request.put("query",query); }
                }
                operation.addExtension("x-request-example",request);
                if(operation.getResponses()==null) { operation.setResponses(new ApiResponses()); }
                if(method==PathItem.HttpMethod.DELETE && path.equals("/api/telegram/link") || path.equals("/api/auth/logout")) {
                    operation.getResponses().remove("200");operation.getResponses().addApiResponse("204",new ApiResponse().description("Disconnected; empty response body"));
                }
                if(method==PathItem.HttpMethod.POST && Set.of("/api/auth/register","/api/telegram/link-token","/api/reference/items").contains(path)) {
                    ApiResponse success=operation.getResponses().remove("200");
                    if(success!=null) { success.setDescription("Created; Location header identifies the resource/settings");operation.getResponses().addApiResponse("201",success); }
                }
                operation.getResponses().forEach((status,response)->{
                    if(status.equals("204")) { response.addExtension("x-response-example",Map.of("status",204,"description","Empty body"));return; }
                    if(response.getContent()!=null && response.getContent().containsKey("*/*")) {
                        MediaType jsonMedia=response.getContent().remove("*/*");response.getContent().addMediaType("application/json",jsonMedia);
                    }
                    if(response.getContent()!=null) { response.getContent().forEach((type,media)->{
                        if(media.getExample()==null && (media.getExamples()==null || media.getExamples().isEmpty())) {
                            media.addExamples("response",new Example().value(ApiExampleValues.response(path,media.getSchema(),schemas)));
                        }
                    }); }
                });
                if(!publicRoute) { error(operation,"401","AUTHENTICATION_REQUIRED","A valid Bearer access token is required; the token may be expired or revoked.",path,Map.of()); }
                if(webhook) {
                    error(operation,"403","TELEGRAM_WEBHOOK_FORBIDDEN","Invalid Telegram webhook secret.",path,Map.of());
                    error(operation,"503","TELEGRAM_UNAVAILABLE","Telegram integration is disabled.",path,Map.of());
                }
                if(path.endsWith("/link-token")||path.equals("/api/telegram/schedule")) { error(operation,"503","TELEGRAM_UNAVAILABLE","Telegram integration is disabled.",path,Map.of()); }
                if(operation.getRequestBody()!=null || operation.getParameters()!=null && operation.getParameters().stream().anyMatch(p->!"header".equals(p.getIn()))) {
                    String field=path.startsWith("/api/auth/")?"email":path.equals("/api/telegram/webhook")?"updateId":path.equals("/api/telegram/schedule")?"timezone":path.endsWith("/configuration")?"questionCount":path.endsWith("/ready")?"ready":path.endsWith("/learning-preferences")?"defaultLevel":operation.getRequestBody()!=null?"requestId":"page";
                    error(operation,"400",null,"Request fields failed validation.",path,Map.of("errors",List.of(Map.of("field",field,"message","must not be null"))));
                    if(path.endsWith("/submissions")||path.endsWith("/responses")||path.endsWith("/answers")) { error(operation,"400","INVALID_ANSWER","Choose one of the displayed values.",path,Map.of("errors",List.of(Map.of("field","answer.optionId","message","Choose one of the displayed values.")))); }
                }
                if(path.contains("{") || path.endsWith("/continue")||path.endsWith("/join")) { error(operation,"404",null,"Resource not found.",path,Map.of()); }
                businessErrors(path,method,operation);
                if(path.startsWith("/api/admin/") || path.equals("/api/auth/admin/bootstrap")) {
                    error(operation,"403","ACCESS_DENIED","Administrator access or a valid one-time bootstrap secret is required.",path,Map.of());
                    error(operation,"409","DRAFT_CHANGED","The draft changed or cannot be edited in its current status.",path,Map.of());
                    error(operation,"400","INVALID_CONTENT","Complete the template, answer key and required media.",path,Map.of());
                }
                if(path.startsWith("/api/shadowing/")) {
                    error(operation,"409","REQUEST_ID_REUSED","This request ID belongs to a different recording.",path,Map.of());
                    error(operation,"409","SHADOWING_STORAGE_FULL","Your saved recordings are full. Delete some of them first.",path,Map.of());
                    if(path.endsWith("/assessments")) { error(operation,"403","CONSENT_REQUIRED","Agree to send this recording to the assessment provider first.",path,Map.of()); }
                    error(operation,"410","RECORDING_EXPIRED","Recording expired or was deleted.",path,Map.of());
                    error(operation,"413","AUDIO_TOO_LARGE","Recording exceeds the upload limit.",path,Map.of());
                    error(operation,"429","SHADOWING_QUOTA","Daily recording or assessment limit reached.",path,Map.of());
                    error(operation,"503","ASSESSMENT_DISABLED","Automatic assessment is not configured; recordings can still be saved.",path,Map.of());
                }
                if(path.startsWith("/api/speech/consents") && method==PathItem.HttpMethod.PUT) {
                    error(operation,"409","CONSENT_OUTDATED","The notice changed. Read it again before agreeing.",path,Map.of());
                    error(operation,"503","ASSESSMENT_DISABLED","Automatic pronunciation assessment is not configured.",path,Map.of());
                }
                if(path.equals("/api/listening/sets") && method==PathItem.HttpMethod.POST) {
                    error(operation,"400","INVALID_LISTENING_SET","A listening set has a name, 1 to 40 sentences of up to 400 characters, and at most 3000 characters in total.",path,Map.of());
                    error(operation,"409","LISTENING_SET_LIMIT","You already have 50 listening sets. Delete one first.",path,Map.of());
                    error(operation,"409","LISTENING_SET_DELETED","This listening set was deleted.",path,Map.of());
                    error(operation,"429","LISTENING_SET_QUOTA","Too many listening sets were made today.",path,Map.of());
                }
                operation.getResponses().addApiResponse("500",new ApiResponse().description("Unexpected server failure; no private exception detail.").content(new Content().addMediaType("application/json",new MediaType().schema(new ObjectSchema()).example(Map.of("timestamp",ApiExampleValues.AT,"status",500,"error","Internal Server Error","path",path)))));
            }));
        };
    }
    private void answerExamples(MediaType media,String path) {
        Map<String,Object> answers=new LinkedHashMap<>();answers.put("singleChoice",Map.of("optionId","b"));answers.put("textInput",Map.of("text","made"));
        answers.put("tileOrder",Map.of("tileIds",List.of("t1","t2","t3")));answers.put("errorCorrection",Map.of("segmentId","since","text","for"));
        answers.put("readingEvidence",Map.of("optionId","a","evidenceId","s1"));
        answers.forEach((name,answer)->media.addExamples(name,new Example().summary("For the corresponding assigned question type").value(Map.of("requestId",ApiExampleValues.UUID_VALUE,"answer",answer))));
        if(path.endsWith("/submissions")) {
            media.addExamples("recordingCompleted",new Example().summary("Self recording is unscored; completion only").value(Map.of("requestId",ApiExampleValues.UUID_VALUE,"answer",Map.of("activityStatus","COMPLETED"))));
            media.addExamples("recordingSkipped",new Example().summary("Skip an unscored self recording").value(Map.of("requestId",ApiExampleValues.UUID_VALUE,"answer",Map.of("activityStatus","SKIPPED"))));
        }
    }
    private void businessErrors(String path,PathItem.HttpMethod method,Operation op) {
        List<String> codes=new ArrayList<>();
        if(path.equals("/api/auth/register")) { codes.add("EMAIL_ALREADY_REGISTERED"); }
        if(path.equals("/api/auth/login")) { error(op,"401","INVALID_CREDENTIALS","Email or password is invalid.",path,Map.of()); }
        if(path.endsWith("/learning-preferences")||path.endsWith("/me/avatar")) { codes.add("CONCURRENT_UPDATE"); }
        if(path.equals("/api/learning/lessons") || path.equals("/api/learning/lessons/{lessonId}") || path.endsWith("/{lessonId}/attempts") || path.endsWith("/submissions")
                || path.equals("/api/review/sessions") || path.endsWith("/responses") || path.endsWith("/hint")
                || path.equals("/api/matches/rooms") || path.equals("/api/matches/rooms/join")) { codes.add("LEVEL_REQUIRED"); }
        if(path.equals("/api/review/sessions")) { codes.addAll(List.of("NO_DUE_ITEMS","REQUEST_ID_REUSED","CONTENT_UNAVAILABLE")); }
        if(path.endsWith("/{lessonId}/attempts")) { codes.addAll(List.of("REQUEST_ID_REUSED","CONTENT_UNAVAILABLE")); }
        if(path.endsWith("/submissions")||path.endsWith("/responses")) { codes.addAll(List.of("REQUEST_ID_REUSED","QUESTION_NOT_CURRENT","CONTENT_UNAVAILABLE")); }
        if(path.endsWith("/submissions")) { codes.add("QUESTION_ALREADY_ANSWERED"); }
        if(path.startsWith("/api/learning/")&&path.endsWith("/{position}")&&method==PathItem.HttpMethod.GET) { codes.add("QUESTION_NOT_CURRENT"); }
        if(path.endsWith("/hint")) { codes.addAll(List.of("QUESTION_NOT_CURRENT","HINT_UNAVAILABLE")); }
        if(path.endsWith("/result")) { codes.add(path.contains("/review/")?"SESSION_NOT_FINISHED":"ATTEMPT_NOT_FINISHED"); }
        if(path.startsWith("/api/matches/")) {
            if(path.endsWith("/rooms")) { codes.add("REQUEST_ID_REUSED"); }
            if(path.endsWith("/join")) { codes.addAll(List.of("ROOM_FULL","ROOM_STARTED")); }
            if(path.endsWith("/configuration")) { codes.addAll(List.of("ROOM_STARTED","ROOM_CAPACITY")); }
            if(path.endsWith("/ready")||path.endsWith("/leave")) { codes.add("ROOM_STARTED"); }
            if(path.endsWith("/start")) { codes.addAll(List.of("PLAYERS_NOT_READY","INSUFFICIENT_CONTENT")); }
            if(path.endsWith("/answers")) { codes.addAll(List.of("REQUEST_ID_REUSED","QUESTION_ALREADY_ANSWERED","QUESTION_NOT_CURRENT","ANSWER_DEADLINE_PASSED","MATCH_NOT_RUNNING","CONTENT_UNAVAILABLE")); }
            if(path.endsWith("/leaderboard")||path.endsWith("/me/mistakes")) { codes.add("MATCH_NOT_FINISHED"); }
            if(path.endsWith("/configuration")||path.endsWith("/start")) { error(op,"403","HOST_REQUIRED","Only the room host may perform this action.",path,Map.of()); }
        }
        if(path.endsWith("/link-token")) { codes.add("TELEGRAM_ALREADY_LINKED"); }
        if(path.equals("/api/telegram/schedule")) { codes.addAll(List.of("TELEGRAM_NOT_LINKED","LEVEL_REQUIRED")); }
        for(String code:codes) { error(op,"409",code,detail(code),path,Map.of()); }
    }
    private String detail(String code) {
        return switch(code) {
            case "NO_DUE_ITEMS" -> "No matching review item is due. Return to learning or check the next due time.";
            case "LEVEL_REQUIRED" -> "Choose a default learning level first.";
            case "REQUEST_ID_REUSED" -> "This request ID was already used with a different payload.";
            case "ANSWER_DEADLINE_PASSED" -> "The answer deadline has passed.";
            case "TELEGRAM_NOT_LINKED" -> "Connect Telegram before configuring a schedule.";
            case "TELEGRAM_ALREADY_LINKED" -> "Disconnect the current Telegram account first.";
            default -> code.replace('_',' ').toLowerCase(Locale.ROOT)+".";
        };
    }
    private void error(Operation op,String status,String code,String detail,String path,Map<String,Object> extra) {
        var response=op.getResponses().get(status);
        if(response==null) { response=new ApiResponse().description("HTTP "+status+" — see named error examples");op.getResponses().addApiResponse(status,response); }
        if(response.getContent()==null) { response.setContent(new Content()); }
        MediaType media=response.getContent().get("application/problem+json");
        if(media==null) { media=new MediaType().schema(new ObjectSchema());response.getContent().addMediaType("application/problem+json",media); }
        Map<String,Object> body=new LinkedHashMap<>();body.put("type","about:blank");body.put("title",status.equals("400")?"Validation failed":status.equals("403")?"Forbidden":status.equals("404")?"Resource not found":status.equals("401")?"Unauthorized":status.equals("503")?"Service Unavailable":"Conflict");
        body.put("status",Integer.parseInt(status));body.put("detail",detail);body.put("instance",path);if(code!=null) { body.put("code",code); }body.putAll(extra);
        media.addExamples(code==null?(status.equals("404")?"notFound":"validation"):code,new Example().value(body));
    }
}
