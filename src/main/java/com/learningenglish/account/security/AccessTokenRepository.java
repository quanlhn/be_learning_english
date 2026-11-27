package com.learningenglish.account.security;
import org.springframework.data.jpa.repository.JpaRepository;
public interface AccessTokenRepository extends JpaRepository<AccessToken,String> { }
