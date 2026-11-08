package org.protobeans.webapp.example.controller;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

import org.junit.jupiter.api.Test;
import org.protobeans.security.model.SignInForm;
import org.protobeans.webapp.example.security.TokenService;
import org.springframework.security.authentication.ott.DefaultOneTimeToken;
import org.springframework.security.authentication.ott.GenerateOneTimeTokenRequest;
import org.springframework.security.authentication.ott.OneTimeToken;
import org.springframework.validation.BeanPropertyBindingResult;

class SignInControllerTest {
    @Test
    void shouldGenerateFreshTokenAfterPasswordAuthentication() {
        var tokenService = new RecordingTokenService();
        var controller = new SignInController();
        controller.tokenService = tokenService;

        var form = new SignInForm();
        form.setLogin("alice@example.com");
        form.setPassword("password");

        var result = controller.processForm(form, new BeanPropertyBindingResult(form, "form"));

        assertEquals("redirect:/", result);
        assertNotNull(tokenService.request);
        assertEquals(form.getLogin(), tokenService.request.getUsername());
    }

    private static class RecordingTokenService extends TokenService {
        private GenerateOneTimeTokenRequest request;

        @Override
        public OneTimeToken generate(GenerateOneTimeTokenRequest request) {
            this.request = request;
            return new DefaultOneTimeToken("fresh-token", request.getUsername(), java.time.Instant.MAX);
        }
    }
}
