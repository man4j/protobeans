package org.protobeans.webapp.example.security;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.protobeans.security.model.AbstractProfile;
import org.protobeans.webapp.example.entity.UserProfile;
import org.protobeans.webapp.example.service.UserProfileService;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.authentication.ott.GenerateOneTimeTokenRequest;
import org.springframework.security.authentication.ott.OneTimeTokenAuthenticationToken;
import org.springframework.security.core.authority.FactorGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.userdetails.UsernameNotFoundException;

class TokenServiceTest {
    private TokenService tokenService;
    private TestUserProfileService profileService;

    @BeforeEach
    void setUp() {
        profileService = new TestUserProfileService();
        tokenService = new TokenService();
        tokenService.profileService = profileService;
    }

    @AfterEach
    void clearSecurityContext() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void shouldGenerateFreshToken() {
        var profile = profile("alice@example.com", "old-token", true);
        profileService.profile = profile;

        var generated = tokenService.generate(new GenerateOneTimeTokenRequest(profile.getLogin()));

        assertEquals(profile.getLogin(), generated.getUsername());
        assertEquals(profile.getConfirmUuid(), generated.getTokenValue());
        assertNotEquals("old-token", generated.getTokenValue());
        assertEquals(1, profileService.updateCount);
    }

    @Test
    void shouldRejectTokenGenerationForUnknownUser() {
        var exception = assertThrows(UsernameNotFoundException.class,
                () -> tokenService.generate(new GenerateOneTimeTokenRequest("unknown@example.com")));

        assertEquals("unknown@example.com", exception.getMessage());
        assertEquals(0, profileService.updateCount);
    }

    @Test
    void shouldNotConsumeTokenOfAnotherUser() {
        var profile = profile("bob@example.com", "bob-token", true);
        profileService.profile = profile;
        authenticateWithPassword("alice@example.com");

        var consumed = tokenService.consume(new OneTimeTokenAuthenticationToken("bob-token"));

        assertNull(consumed);
        assertEquals("bob-token", profile.getConfirmUuid());
        assertEquals(0, profileService.updateCount);
    }

    @Test
    void shouldConsumeTokenBoundToSameUser() {
        var profile = profile("alice@example.com", "alice-token", false);
        profileService.profile = profile;
        authenticateWithPassword(profile.getLogin());

        var consumed = tokenService.consume(new OneTimeTokenAuthenticationToken("alice-token"));

        assertNotNull(consumed);
        assertEquals(profile.getLogin(), consumed.getUsername());
        assertNotEquals("alice-token", profile.getConfirmUuid());
        assertTrue(profile.isConfirmed());
        assertEquals(1, profileService.updateCount);
    }

    @Test
    void shouldKeepEmailConfirmationFlowWithoutExpectedUser() {
        var profile = profile("alice@example.com", "confirmation-token", false);
        profileService.profile = profile;

        var consumed = tokenService.consume(new OneTimeTokenAuthenticationToken("confirmation-token"));

        assertNotNull(consumed);
        assertFalse(consumed.getTokenValue().isBlank());
        assertTrue(profile.isConfirmed());
        assertEquals(1, profileService.updateCount);
    }

    private void authenticateWithPassword(String username) {
        var passwordAuthority = FactorGrantedAuthority.fromAuthority(FactorGrantedAuthority.PASSWORD_AUTHORITY);
        var authentication = UsernamePasswordAuthenticationToken.authenticated(
                username, null, List.of(passwordAuthority));
        SecurityContextHolder.getContext().setAuthentication(authentication);
    }

    private UserProfile profile(String email, String token, boolean confirmed) {
        var profile = new UserProfile();
        profile.setEmail(email);
        profile.setConfirmUuid(token);
        profile.setConfirmed(confirmed);
        return profile;
    }

    private static class TestUserProfileService extends UserProfileService {
        private UserProfile profile;
        private int updateCount;

        @Override
        public UserProfile getByLogin(String login) {
            return profile != null && profile.getLogin().equals(login) ? profile : null;
        }

        @Override
        public UserProfile getByToken(String token) {
            return profile != null && profile.getConfirmUuid().equals(token) ? profile : null;
        }

        @Override
        public UserProfile update(AbstractProfile profile) {
            updateCount++;
            return (UserProfile) profile;
        }
    }
}
