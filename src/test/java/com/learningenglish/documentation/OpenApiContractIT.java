package com.learningenglish.documentation;

import java.nio.file.*;
import java.util.*;
import com.fasterxml.jackson.databind.*;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.*;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.servlet.mvc.method.annotation.RequestMappingHandlerMapping;
import static org.assertj.core.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;

@SpringBootTest(properties={"app.matches.scheduling-enabled=false","app.telegram.worker-enabled=false"})
@AutoConfigureMockMvc @ActiveProfiles({"test","reference"})
class OpenApiContractIT {
    @Autowired MockMvc mvc;
    @Autowired ObjectMapper mapper;
    @Autowired @Qualifier("requestMappingHandlerMapping") RequestMappingHandlerMapping mappings;
    @Test void everyControllerOperationHasValidReferencesExamplesAndCorrectWebhookSecurity() throws Exception {
        var response=mvc.perform(get("/v3/api-docs")).andReturn().getResponse();assertThat(response.getStatus()).isEqualTo(200);
        JsonNode document=mapper.readTree(response.getContentAsByteArray());JsonNode paths=document.path("paths");
        mappings.getHandlerMethods().forEach((mapping,handler)->{
            if(handler.getBeanType().getPackageName().startsWith("com.learningenglish")) {
                for(String path:mapping.getPatternValues()) { for(var method:mapping.getMethodsCondition().getMethods()) {
                    assertThat(paths.path(path).has(method.name().toLowerCase())).describedAs(method+" "+path).isTrue();
                } }
            }
        });
        validateReferences(document,document);
        assertThat(document.at("/components/securitySchemes/bearerAuth/bearerFormat").asText()).isEqualTo("JWT");
        assertThat(document.at("/components/schemas/AuthenticationResponse/properties/accessToken/description").asText()).contains("email","roles","JWT");
        String jwtExample=paths.path("/api/auth/login").path("post").path("responses").path("200").path("content").path("application/json").path("examples").path("response").path("value").path("accessToken").asText();
        assertThat(jwtExample.split("\\.")).hasSize(3);
        var claims=mapper.readTree(Base64.getUrlDecoder().decode(jwtExample.split("\\.")[1]));
        assertThat(claims.path("email").asText()).isEqualTo("mai@example.com");
        paths.fields().forEachRemaining(path->path.getValue().fields().forEachRemaining(operation->{
            if(!Set.of("get","post","put","delete","patch").contains(operation.getKey())) { return; }
            JsonNode op=operation.getValue();
            assertThat(op.path("description").asText().length()).describedAs(path.getKey()).isGreaterThan(80);
            assertThat(op.path("parameters").toString()).doesNotContain("X-CSRF-TOKEN");assertThat(op.has("x-request-example")).describedAs(path.getKey()).isTrue();
            assertThat(op.path("responses").size()).isGreaterThan(1);
            if(op.has("requestBody")) { op.path("requestBody").path("content").forEach(media->{
                assertThat(media.path("examples").size()).isPositive();
                media.path("examples").forEach(example->validateExample(document,media.path("schema"),example.path("value")));
            }); }
            op.path("responses").fields().forEachRemaining(status->{
                if(status.getKey().equals("204")) { assertThat(status.getValue().has("x-response-example")).isTrue();return; }
                assertThat(status.getValue().path("content").size()).describedAs(path.getKey()+" response "+status.getKey()).isPositive();
                status.getValue().path("content").forEach(media->{
                    assertThat(media.has("example")||media.path("examples").size()>0).describedAs(path.getKey()+" example "+status.getKey()).isTrue();
                    if(media.has("example")) { validateExample(document,media.path("schema"),media.path("example")); }
                    media.path("examples").forEach(example->validateExample(document,media.path("schema"),example.path("value")));
                });
            });
        }));
        var webhook=paths.path("/api/telegram/webhook").path("post");
        assertThat(webhook.path("security").toString()).contains("telegramWebhook").doesNotContain("session");
        assertThat(webhook.path("parameters").toString()).doesNotContain("X-CSRF-TOKEN");
        assertThat(paths.path("/api/auth/logout").path("post").path("responses").has("204")).isTrue();
        String export=System.getProperty("openapi.export");
        if(export!=null) { Path file=Path.of(export);Files.createDirectories(file.toAbsolutePath().getParent());Files.writeString(file,mapper.writerWithDefaultPrettyPrinter().writeValueAsString(document)+"\n"); }
    }
    private void validateReferences(JsonNode node,JsonNode root) {
        if(node.has("$ref")) { String ref=node.get("$ref").asText();assertThat(ref).startsWith("#/");assertThat(root.at(ref.substring(1)).isMissingNode()).describedAs(ref).isFalse(); }
        if(node.isContainerNode()) { node.forEach(child->validateReferences(child,root)); }
    }
    private void validateExample(JsonNode root,JsonNode schema,JsonNode value) {
        if(schema.has("$ref")) { validateExample(root,root.at(schema.get("$ref").asText().substring(1)),value);return; }
        if(value.isNull()||schema.isMissingNode()) { return; }
        if(schema.has("enum")) { boolean found=false;for(JsonNode e:schema.path("enum")) { found|=e.equals(value); }assertThat(found).describedAs("enum "+schema+" example "+value).isTrue(); }
        if(value.isObject()) {
            schema.path("required").forEach(field->assertThat(value.hasNonNull(field.asText())).describedAs("required "+field+" in "+value).isTrue());
            if(schema.has("properties")) { value.fieldNames().forEachRemaining(field->assertThat(schema.path("properties").has(field)).describedAs("unknown example field "+field+" for "+schema.path("properties").fieldNames()).isTrue()); }
            value.fields().forEachRemaining(field->validateExample(root,schema.path("properties").path(field.getKey()),field.getValue()));
        }
        if(value.isArray()) { value.forEach(item->validateExample(root,schema.path("items"),item)); }
        if(value.isNumber()&&schema.has("minimum")) { assertThat(value.asDouble()).isGreaterThanOrEqualTo(schema.path("minimum").asDouble()); }
        if(value.isNumber()&&schema.has("maximum")) { assertThat(value.asDouble()).isLessThanOrEqualTo(schema.path("maximum").asDouble()); }
    }
}
