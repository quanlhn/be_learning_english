package com.learningenglish.telegram;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.swagger.v3.oas.annotations.enums.*;
import io.swagger.v3.oas.annotations.security.SecurityScheme;
import jakarta.servlet.*;
import jakarta.servlet.http.*;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.*;
import org.springframework.core.annotation.Order;
import org.springframework.http.ProblemDetail;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.access.intercept.AuthorizationFilter;
import org.springframework.web.filter.OncePerRequestFilter;

@Configuration(proxyBeanMethods=false)
@EnableConfigurationProperties(TelegramProperties.class)
@SecurityScheme(name="telegramWebhook",type=SecuritySchemeType.APIKEY,in=SecuritySchemeIn.HEADER,
        paramName="X-Telegram-Bot-Api-Secret-Token",description="Server-side Telegram webhook secret; never use the browser CSRF token here.")
public class TelegramWebhookSecurity {
    @Bean @Order(1)
    SecurityFilterChain telegramWebhookChain(HttpSecurity http,TelegramProperties properties,ObjectMapper mapper) throws Exception {
        return http.securityMatcher(request -> "POST".equals(request.getMethod())
                        && (request.getContextPath()+"/api/telegram/webhook").equals(request.getRequestURI()))
                .csrf(AbstractHttpConfigurer::disable).formLogin(AbstractHttpConfigurer::disable).httpBasic(AbstractHttpConfigurer::disable)
                .logout(AbstractHttpConfigurer::disable).requestCache(AbstractHttpConfigurer::disable)
                .sessionManagement(s->s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(a->a.anyRequest().permitAll())
                .addFilterBefore(new SecretFilter(properties,mapper),AuthorizationFilter.class).build();
    }
    static class SecretFilter extends OncePerRequestFilter {
        private final TelegramProperties properties;private final ObjectMapper mapper;
        SecretFilter(TelegramProperties p,ObjectMapper m) { properties=p;mapper=m; }
        @Override protected void doFilterInternal(HttpServletRequest request,HttpServletResponse response,FilterChain chain) throws ServletException,IOException {
            String supplied=request.getHeader("X-Telegram-Bot-Api-Secret-Token");
            if(!properties.enabled() || supplied==null || supplied.length()>256 || !MessageDigest.isEqual(
                    properties.webhookSecret().getBytes(StandardCharsets.UTF_8),supplied.getBytes(StandardCharsets.UTF_8))) {
                int status=properties.enabled()?403:503;
                ProblemDetail problem=ProblemDetail.forStatusAndDetail(org.springframework.http.HttpStatusCode.valueOf(status),properties.enabled()?"Invalid Telegram webhook secret.":"Telegram integration is disabled.");
                problem.setTitle(properties.enabled()?"Forbidden":"Service Unavailable");
                problem.setProperty("code",properties.enabled()?"TELEGRAM_WEBHOOK_FORBIDDEN":"TELEGRAM_UNAVAILABLE");
                response.setStatus(status);response.setContentType("application/problem+json");mapper.writeValue(response.getOutputStream(),problem);return;
            }
            chain.doFilter(request,response);
        }
    }
}
