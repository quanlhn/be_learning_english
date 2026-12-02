package com.learningenglish.account.security;

import java.io.IOException;
import java.util.List;
import jakarta.servlet.*;
import jakarta.servlet.http.*;
import org.springframework.security.authentication.*;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.filter.OncePerRequestFilter;

public class AccessTokenFilter extends OncePerRequestFilter {
    private final AccessTokenService tokens;
    private final SecurityProblemHandler problems;
    public AccessTokenFilter(AccessTokenService tokens,SecurityProblemHandler problems) { this.tokens=tokens;this.problems=problems; }
    @Override protected boolean shouldNotFilter(HttpServletRequest request) {
        String path=request.getRequestURI().substring(request.getContextPath().length());
        return "POST".equals(request.getMethod()) && (path.equals("/api/auth/register")||path.equals("/api/auth/login")||path.equals("/api/auth/admin/bootstrap"));
    }
    @Override protected void doFilterInternal(HttpServletRequest request,HttpServletResponse response,FilterChain chain) throws ServletException,IOException {
        String header=request.getHeader("Authorization");
        if(header!=null) {
            String raw=header.regionMatches(true,0,"Bearer ",0,7)?header.substring(7):null;
            var owner=tokens.authenticate(raw);
            if(owner.isEmpty()||java.util.Collections.list(request.getHeaders("Authorization")).size()!=1) {
                problems.commence(request,response,new BadCredentialsException("Invalid access token."));return;
            }
            var context=SecurityContextHolder.createEmptyContext();
            context.setAuthentication(UsernamePasswordAuthenticationToken.authenticated(owner.get().toString(),null,tokens.authorities(owner.get())));
            SecurityContextHolder.setContext(context);
        }
        chain.doFilter(request,response);
    }
}
