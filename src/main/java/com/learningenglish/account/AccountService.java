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
    public void requireAdmin(UUID actor) {
        if(!requireAccount(actor).getRoles().contains(AccountRole.ADMIN)) {
            throw new org.springframework.security.access.AccessDeniedException("Administrator access is required.");
        }
    }
    public java.util.Set<AccountRole> currentRoles(UUID accountId) { return requireAccount(accountId).getRoles(); }
    @Transactional
    public AccountResponse createAdmin(UUID actor,RegistrationRequest request) {
        requireAdmin(actor); return registerAdmin(request);
    }
    @Transactional
    public AccountResponse registerAdmin(RegistrationRequest request) {
        // Internal boundary for the guarded bootstrap/admin service, never exposed as public registration.
        var created=register(request);var account=requireAccount(created.id());account.grantAdmin();repository.flush();
        return mapper.toResponse(account);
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

    @Transactional
    public AccountResponse chooseAvatar(UUID accountId, AvatarKey avatar) {
        Account account = requireAccount(accountId);
        account.chooseAvatar(avatar);
        repository.flush();
        return mapper.toResponse(account);
    }

    @Override
    public UserDetails loadUserByUsername(String email) {
        Account account = repository.findByEmail(EmailAddress.normalize(email))
                .orElseThrow(() -> new UsernameNotFoundException("Invalid credentials."));
        // Session identity is the immutable account ID, never a client-supplied owner ID.
        return User.withUsername(account.getId().toString()).password(account.getPasswordHash())
                .roles(account.getRoles().stream().map(Enum::name).toArray(String[]::new)).build();
    }

    private Account requireAccount(UUID id) {
        return repository.findById(id)
                .orElseThrow(() -> new UsernameNotFoundException("Account is no longer available."));
    }
}
