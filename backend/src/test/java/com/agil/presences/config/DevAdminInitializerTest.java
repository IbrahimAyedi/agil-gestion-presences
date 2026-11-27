package com.agil.presences.config;

import com.agil.presences.user.Role;
import com.agil.presences.user.UserAccount;
import com.agil.presences.user.UserAccountRepository;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.boot.DefaultApplicationArguments;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Profile;
import org.springframework.security.crypto.factory.PasswordEncoderFactories;
import org.springframework.security.crypto.password.PasswordEncoder;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class DevAdminInitializerTest {

    private final PasswordEncoder passwordEncoder = PasswordEncoderFactories.createDelegatingPasswordEncoder();

    @Test
    void isRestrictedToDevProfileAndExplicitOptIn() {
        Profile profile = DevAdminInitializer.class.getAnnotation(Profile.class);
        ConditionalOnProperty condition = DevAdminInitializer.class.getAnnotation(ConditionalOnProperty.class);

        assertThat(profile).isNotNull();
        assertThat(profile.value()).containsExactly("dev");
        assertThat(condition).isNotNull();
        assertThat(condition.prefix()).isEqualTo("app.bootstrap.admin");
        assertThat(condition.name()).containsExactly("enabled");
        assertThat(condition.havingValue()).isEqualTo("true");
        assertThat(condition.matchIfMissing()).isFalse();
    }

    @Test
    void createsAdminAccountWithBcryptHashWhenAbsent() {
        UserAccountRepository users = mock(UserAccountRepository.class);
        when(users.existsByEmailIgnoreCase("admin.dev@agil.local")).thenReturn(false);

        DevAdminProperties props = new DevAdminProperties(true, "Admin Dev", "Admin.Dev@agil.local", "TempPass123!");
        DevAdminInitializer initializer = new DevAdminInitializer(props, users, passwordEncoder);

        initializer.run(new DefaultApplicationArguments());

        ArgumentCaptor<UserAccount> captor = ArgumentCaptor.forClass(UserAccount.class);
        verify(users).save(captor.capture());
        UserAccount saved = captor.getValue();
        assertThat(saved.getName()).isEqualTo("Admin Dev");
        assertThat(saved.getEmail()).isEqualTo("admin.dev@agil.local");
        assertThat(saved.getRole()).isEqualTo(Role.ADMIN);
        assertThat(saved.isActive()).isTrue();
        assertThat(saved.getPasswordHash()).startsWith("{bcrypt}");
        assertThat(passwordEncoder.matches("TempPass123!", saved.getPasswordHash())).isTrue();
    }

    @Test
    void isIdempotentAndNeverOverwritesExistingAccount() {
        UserAccountRepository users = mock(UserAccountRepository.class);
        when(users.existsByEmailIgnoreCase("admin.dev@agil.local")).thenReturn(true);

        DevAdminProperties props = new DevAdminProperties(true, "Admin Dev", "admin.dev@agil.local", "TempPass123!");
        DevAdminInitializer initializer = new DevAdminInitializer(props, users, passwordEncoder);

        initializer.run(new DefaultApplicationArguments());

        verify(users, never()).save(any());
    }

    @Test
    void rejectsMissingConfigurationWithoutDefaultSecret() {
        UserAccountRepository users = mock(UserAccountRepository.class);
        DevAdminProperties props = new DevAdminProperties(true, "Admin Dev", "admin.dev@agil.local", " ");
        DevAdminInitializer initializer = new DevAdminInitializer(props, users, passwordEncoder);

        assertThatThrownBy(() -> initializer.run(new DefaultApplicationArguments()))
            .isInstanceOf(IllegalStateException.class);
        verify(users, never()).save(any());
    }
}
