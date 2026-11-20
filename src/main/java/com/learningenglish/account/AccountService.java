package com.learningenglish.account;

import java.util.UUID;
import java.sql.SQLException;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
public class AccountService implements UserDetailsService {

    private final AccountRepository repository;
    private final PasswordEncoder passwordEncoder;
    private final AccountMapper mapper;

    public AccountService(AccountRepository repository, PasswordEncoder passwordEncoder, AccountMapper mapper) {
        this.repository = repository;
        this.passwordEncoder = passwordEncoder;
        this.mapper = mapper;
    }

    @Transactional
    public AccountResponse register(RegistrationRequest request) {
        String email = EmailAddress.normalize(request.email());
        if (repository.existsByEmail(email)) {
            throw new EmailAlreadyRegisteredException();
        }
        Account account = new Account(email, passwordEncoder.encode(request.password()));
        try {
            return mapper.toResponse(repository.saveAndFlush(account));
        } catch (DataIntegrityViolationException exception) {
            // The unique constraint closes the race between the existence check and insert.
            if (exception.getMostSpecificCause() instanceof SQLException sql && "23505".equals(sql.getSQLState())) {
                throw new EmailAlreadyRegisteredException();
            }
            throw exception;
        }
    }

    public AccountResponse getProfile(UUID accountId) {
        return mapper.toResponse(requireAccount(accountId));
    }

    /** Keep the owner lock in the caller's transaction while changing learning state. */
    @Transactional
    public AccountResponse lockProfileForLearningWrite(UUID accountId) {
        return mapper.toResponse(repository.findForLearningWrite(accountId)
                .orElseThrow(() -> new UsernameNotFoundException("Account is no longer available.")));
    }

    @Transactional
    public AccountResponse replaceLearningPreferences(UUID accountId, LearningPreferencesRequest request) {
        Account account = requireAccount(accountId);
        account.replaceLearningPreferences(request.defaultLevel(), request.areaLevels());
        repository.flush();
        return mapper.toResponse(account);
    }

    @Override
    public UserDetails loadUserByUsername(String email) {
        Account account = repository.findByEmail(EmailAddress.normalize(email))
                .orElseThrow(() -> new UsernameNotFoundException("Invalid credentials."));
        // Session identity is the immutable account ID, never a client-supplied owner ID.
        return User.withUsername(account.getId().toString()).password(account.getPasswordHash())
                .roles("LEARNER").build();
    }

    private Account requireAccount(UUID id) {
        return repository.findById(id)
                .orElseThrow(() -> new UsernameNotFoundException("Account is no longer available."));
    }
}
