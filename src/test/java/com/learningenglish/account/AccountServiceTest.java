package com.learningenglish.account;

import java.util.Map;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.crypto.password.PasswordEncoder;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AccountServiceTest {

    @Mock
    private AccountRepository repository;

    @Mock
    private PasswordEncoder passwordEncoder;

    @Spy
    private AccountMapper mapper = new AccountMapper();

    @InjectMocks
    private AccountService service;

    @Test
    void registrationNormalizesEmailAndPersistsOnlyEncodedPassword() {
        when(passwordEncoder.encode("password123")).thenReturn("encoded-password");
        when(repository.saveAndFlush(any(Account.class))).thenAnswer(invocation -> invocation.getArgument(0));

        AccountResponse result = service.register(new RegistrationRequest("  Person@Example.COM  ", "password123"));

        ArgumentCaptor<Account> saved = ArgumentCaptor.forClass(Account.class);
        verify(repository).saveAndFlush(saved.capture());
        assertThat(saved.getValue().getEmail()).isEqualTo("person@example.com");
        assertThat(saved.getValue().getPasswordHash()).isEqualTo("encoded-password");
        assertThat(result.levelConfigured()).isFalse();
        assertThat(result.effectiveLevels()).isEmpty();
    }

    @Test
    void knownDuplicateDoesNotHashOrInsert() {
        when(repository.existsByEmail("person@example.com")).thenReturn(true);
        assertThatThrownBy(() -> service.register(new RegistrationRequest("Person@Example.com", "password123")))
                .isInstanceOf(EmailAlreadyRegisteredException.class);
        verify(passwordEncoder, never()).encode(any());
        verify(repository, never()).saveAndFlush(any());
    }

    @Test
    void concurrentUniqueConstraintViolationHasSameSafeDuplicateError() {
        when(passwordEncoder.encode(any())).thenReturn("encoded-password");
        when(repository.saveAndFlush(any())).thenThrow(new DataIntegrityViolationException("private database details",
                new java.sql.SQLException("private database details", "23505")));
        assertThatThrownBy(() -> service.register(new RegistrationRequest("person@example.com", "password123")))
                .isInstanceOf(EmailAlreadyRegisteredException.class).hasMessage("Email is already registered.");
    }

    @Test
    void otherDatabaseFailuresAreNotMislabeledAsDuplicateEmail() {
        when(passwordEncoder.encode(any())).thenReturn("encoded-password");
        DataIntegrityViolationException failure = new DataIntegrityViolationException("check constraint failure",
                new java.sql.SQLException("check constraint failure", "23514"));
        when(repository.saveAndFlush(any())).thenThrow(failure);
        assertThatThrownBy(() -> service.register(new RegistrationRequest("person@example.com", "password123")))
                .isSameAs(failure);
    }

    @Test
    void effectiveLevelsUseOverridesAndResetToChangedDefault() {
        Account account = new Account("person@example.com", "encoded-password");
        when(repository.findById(account.getId())).thenReturn(Optional.of(account));

        AccountResponse first = service.replaceLearningPreferences(account.getId(),
                new LearningPreferencesRequest(EnglishLevel.B2, Map.of(StudyArea.READING, EnglishLevel.C1)));
        assertThat(first.effectiveLevels()).hasSize(5)
                .containsEntry(StudyArea.READING, EnglishLevel.C1)
                .containsEntry(StudyArea.LISTENING, EnglishLevel.B2);

        AccountResponse reset = service.replaceLearningPreferences(account.getId(),
                new LearningPreferencesRequest(EnglishLevel.C2, Map.of()));
        assertThat(reset.areaLevels()).isEmpty();
        assertThat(reset.effectiveLevels().values()).containsOnly(EnglishLevel.C2);
    }

    @Test
    void authenticationUsesImmutableIdAndNeverExposesPasswordInRequestToString() {
        Account account = new Account("person@example.com", "encoded-password");
        when(repository.findByEmail("person@example.com")).thenReturn(Optional.of(account));
        assertThat(service.loadUserByUsername(" PERSON@EXAMPLE.COM ").getUsername())
                .isEqualTo(account.getId().toString());
        assertThat(new RegistrationRequest("person@example.com", "private-password").toString())
                .doesNotContain("person@example.com", "private-password");
        assertThat(new LoginRequest("person@example.com", "private-password", null).toString())
                .doesNotContain("person@example.com", "private-password");
    }
}
