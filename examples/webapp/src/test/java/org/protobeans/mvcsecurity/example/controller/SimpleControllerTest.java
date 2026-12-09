package org.protobeans.mvcsecurity.example.controller;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse.BodyHandlers;
import java.util.Set;

import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.protobeans.mvc.config.MvcInitializer;
import org.protobeans.webapp.example.Main;
import org.protobeans.webapp.example.security.TokenService;
import org.protobeans.webapp.example.service.UserProfileService;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.ott.GenerateOneTimeTokenRequest;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.FactorGrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.authentication.ott.GenerateOneTimeTokenFilter;
import org.springframework.security.web.authentication.ott.OneTimeTokenAuthenticationFilter;
import org.springframework.security.web.authentication.ui.DefaultOneTimeTokenSubmitPageGeneratingFilter;
import org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers;
import org.springframework.security.web.FilterChainProxy;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.ContextConfiguration;
import org.springframework.test.context.junit.jupiter.SpringExtension;
import org.springframework.test.context.web.WebAppConfiguration;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders;
import org.springframework.test.web.servlet.result.MockMvcResultMatchers;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.transaction.support.TransactionTemplate;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.security.test.web.servlet.response.SecurityMockMvcResultMatchers.authenticated;
import static org.springframework.security.test.web.servlet.response.SecurityMockMvcResultMatchers.unauthenticated;

@ExtendWith(SpringExtension.class)
@ContextConfiguration(classes=Main.class)
@WebAppConfiguration 
@DirtiesContext
public class SimpleControllerTest {
    private MockMvc mockMvc;
    
    @BeforeEach
    public void initMockMvc() {
        //WebApplicationContext knows which Servlet it is associated with (by having a link to the ServletContext)
        mockMvc = MockMvcBuilders.webAppContextSetup(MvcInitializer.rootApplicationContext)
                                 .apply(SecurityMockMvcConfigurers.springSecurity())
                                 .build();
    }
    
    @Test
    public void shouldWork() throws Exception {
        mockMvc.perform(MockMvcRequestBuilders.get("/signin")).andExpect(MockMvcResultMatchers.status().isOk());
    }

    @Test
    public void shouldPersistProfilesAndPasswordChanges() {
        var context = MvcInitializer.rootApplicationContext;
        var profileService = context.getBean(UserProfileService.class);
        var passwordEncoder = context.getBean(PasswordEncoder.class);
        var transactionTemplate = context.getBean(TransactionTemplate.class);

        transactionTemplate.executeWithoutResult(status -> {
            var admin = profileService.getByLogin("mylonglongname@gmail.com");
            Assertions.assertEquals(Set.of("ROLE_ADMIN"), admin.getRoles());

            var login = "mybatis-profile@example.com";
            var profile = profileService.createAndSave(login, "initial", "MyBatis profile", false,
                    "ROLE_USER", "ROLE_REVIEWER");
            var saved = profileService.getByToken(profile.getConfirmUuid());
            Assertions.assertEquals(login, saved.getLogin());
            Assertions.assertEquals("MyBatis profile", saved.getUserName());
            Assertions.assertEquals(Set.of("ROLE_USER", "ROLE_REVIEWER"), saved.getRoles());
            Assertions.assertFalse(saved.isConfirmed());

            profileService.updatePassword(login, "updated");
            var updated = profileService.getByLogin(login);
            Assertions.assertTrue(passwordEncoder.matches("updated", updated.getPassword()));
            Assertions.assertEquals(saved.getConfirmUuid(), updated.getConfirmUuid());

            var noRoles = profileService.createAndSave("mybatis-no-roles@example.com", "initial", "No roles", true);
            Assertions.assertTrue(profileService.getByLogin(noRoles.getLogin()).getRoles().isEmpty());
            status.setRollbackOnly();
        });
    }

    @Test
    public void shouldPostOttFormToStandardAuthenticationEndpoint() throws Exception {
        mockMvc.perform(MockMvcRequestBuilders.get("/signin_ott"))
               .andExpect(MockMvcResultMatchers.status().isOk())
               .andExpect(result -> Assertions.assertTrue(
                       result.getResponse().getContentAsString().contains("action=\"/login/ott\"")));
    }

    @Test
    public void shouldReturnToOttFormAfterInvalidToken() throws Exception {
        var username = "mylonglongname@gmail.com";
        var passwordAuthority = FactorGrantedAuthority.fromAuthority(FactorGrantedAuthority.PASSWORD_AUTHORITY);

        mockMvc.perform(MockMvcRequestBuilders.post("/login/ott")
                        .with(user(username).authorities(passwordAuthority))
                        .with(csrf())
                        .param("token", "invalid-token"))
               .andExpect(MockMvcResultMatchers.status().is3xxRedirection())
               .andExpect(MockMvcResultMatchers.redirectedUrl("/signin_ott?error"));

        mockMvc.perform(MockMvcRequestBuilders.get("/signin_ott").queryParam("error", ""))
               .andExpect(MockMvcResultMatchers.status().isOk())
               .andExpect(MockMvcResultMatchers.model().attributeHasFieldErrors("form", "token"));
    }

    @Test
    public void shouldCompleteAjaxPasswordAndOneTimeTokenLoginFlow() throws Exception {
        var profileService = MvcInitializer.rootApplicationContext.getBean(UserProfileService.class);
        var passwordEncoder = MvcInitializer.rootApplicationContext.getBean(PasswordEncoder.class);
        var username = "mylonglongname@gmail.com";
        var password = "test-password";
        var profile = profileService.getByLogin(username);
        var previousPassword = profile.getPassword();
        var previousToken = profile.getConfirmUuid();
        var previouslyConfirmed = profile.isConfirmed();

        try {
            profile.setPassword(passwordEncoder.encode(password));
            profile.setConfirmed(true);
            profileService.update(profile);

            var passwordResult = mockMvc.perform(MockMvcRequestBuilders.post("/signin")
                            .with(csrf())
                            .param("login", username)
                            .param("password", password))
                    .andExpect(MockMvcResultMatchers.status().is3xxRedirection())
                    .andExpect(MockMvcResultMatchers.redirectedUrl("/"))
                    .andExpect(authenticated().withUsername(username)
                            .withAuthentication(this::assertPasswordOnlyAuthority))
                    .andReturn();

            var session = (MockHttpSession) passwordResult.getRequest().getSession(false);
            Assertions.assertNotNull(session);
            var tokenGeneratedByPasswordForm = profileService.getByLogin(username).getConfirmUuid();
            Assertions.assertNotEquals(previousToken, tokenGeneratedByPasswordForm);

            mockMvc.perform(MockMvcRequestBuilders.get("/")
                            .session(session)
                            .accept(MediaType.TEXT_HTML))
                   .andExpect(MockMvcResultMatchers.status().is3xxRedirection())
                   .andExpect(MockMvcResultMatchers.redirectedUrl(
                           "/signin_ott?factor.type=ott&factor.reason=missing"));

            mockMvc.perform(MockMvcRequestBuilders.post("/ott/generate")
                            .session(session)
                            .with(csrf()))
                   .andExpect(MockMvcResultMatchers.status().isNoContent());

            var tokenGeneratedByAjax = profileService.getByLogin(username).getConfirmUuid();
            Assertions.assertNotEquals(tokenGeneratedByPasswordForm, tokenGeneratedByAjax);

            mockMvc.perform(MockMvcRequestBuilders.post("/login/ott")
                            .session(session)
                            .with(csrf())
                            .param("token", tokenGeneratedByAjax))
                   .andExpect(MockMvcResultMatchers.status().is3xxRedirection())
                   .andExpect(authenticated().withUsername(username)
                           .withAuthentication(this::assertMfaAuthorities));

            mockMvc.perform(MockMvcRequestBuilders.get("/").session(session))
                   .andExpect(MockMvcResultMatchers.status().isOk())
                   .andExpect(authenticated().withUsername(username)
                           .withAuthentication(this::assertMfaAuthorities));
        } finally {
            profile = profileService.getByLogin(username);
            profile.setPassword(previousPassword);
            profile.setConfirmUuid(previousToken);
            profile.setConfirmed(previouslyConfirmed);
            profileService.update(profile);
        }
    }

    @Test
    public void shouldCustomizeOnlyMvcSecurityFilterChain() {
        var securityFilterChain = MvcInitializer.rootApplicationContext.getBean(FilterChainProxy.class);

        assertMvcOnlyFilter(securityFilterChain, GenerateOneTimeTokenFilter.class);
        assertMvcOnlyFilter(securityFilterChain, OneTimeTokenAuthenticationFilter.class);
        Assertions.assertFalse(hasFilter(securityFilterChain, "/", DefaultOneTimeTokenSubmitPageGeneratingFilter.class));
    }

    @Test
    public void shouldNotGenerateOneTimeTokenWithoutPasswordFactor() throws Exception {
        var profileService = MvcInitializer.rootApplicationContext.getBean(UserProfileService.class);
        var username = "mylonglongname@gmail.com";
        var previousToken = profileService.getByLogin(username).getConfirmUuid();

        mockMvc.perform(MockMvcRequestBuilders.post("/ott/generate")
                        .with(csrf())
                        .param("username", username))
               .andExpect(MockMvcResultMatchers.status().is3xxRedirection());

        Assertions.assertEquals(previousToken, profileService.getByLogin(username).getConfirmUuid());
    }

    @Test
    public void shouldGenerateOneTimeTokenForPasswordAuthenticatedUser() throws Exception {
        var profileService = MvcInitializer.rootApplicationContext.getBean(UserProfileService.class);
        var username = "mylonglongname@gmail.com";
        var previousToken = profileService.getByLogin(username).getConfirmUuid();
        var passwordAuthority = FactorGrantedAuthority.fromAuthority(FactorGrantedAuthority.PASSWORD_AUTHORITY);

        try {
            mockMvc.perform(MockMvcRequestBuilders.post("/ott/generate")
                            .with(user(username).authorities(passwordAuthority))
                            .with(csrf())
                            .param("username", "another-user@example.com"))
                   .andExpect(MockMvcResultMatchers.status().isNoContent());

            Assertions.assertNotEquals(previousToken, profileService.getByLogin(username).getConfirmUuid());
        } finally {
            var profile = profileService.getByLogin(username);
            profile.setConfirmUuid(previousToken);
            profileService.update(profile);
        }
    }

    @Test
    public void shouldAuthenticateWithOneTimeTokenOnlyOnce() throws Exception {
        var profileService = MvcInitializer.rootApplicationContext.getBean(UserProfileService.class);
        var tokenService = MvcInitializer.rootApplicationContext.getBean(TokenService.class);
        var username = "mylonglongname@gmail.com";
        var profile = profileService.getByLogin(username);
        var previousToken = profile.getConfirmUuid();
        var previouslyConfirmed = profile.isConfirmed();
        var passwordAuthority = FactorGrantedAuthority.fromAuthority(FactorGrantedAuthority.PASSWORD_AUTHORITY);
        var token = tokenService.generate(new GenerateOneTimeTokenRequest(username)).getTokenValue();

        try {
            var result = mockMvc.perform(MockMvcRequestBuilders.post("/login/ott")
                                    .with(user(username).authorities(passwordAuthority))
                                    .with(csrf())
                                    .param("token", token))
                                .andExpect(MockMvcResultMatchers.status().is3xxRedirection())
                                .andExpect(authenticated().withUsername(username)
                                        .withAuthentication(this::assertMfaAuthorities))
                                .andReturn();

            var session = (MockHttpSession) result.getRequest().getSession(false);
            Assertions.assertNotNull(session);
            mockMvc.perform(MockMvcRequestBuilders.get("/").session(session))
                   .andExpect(authenticated().withUsername(username)
                           .withAuthentication(this::assertMfaAuthorities));

            mockMvc.perform(MockMvcRequestBuilders.post("/login/ott")
                            .with(user(username).authorities(passwordAuthority))
                            .with(csrf())
                            .param("token", token))
                   .andExpect(MockMvcResultMatchers.status().is3xxRedirection())
                   .andExpect(unauthenticated());
        } finally {
            profile = profileService.getByLogin(username);
            profile.setConfirmUuid(previousToken);
            profile.setConfirmed(previouslyConfirmed);
            profileService.update(profile);
        }
    }

    @Test
    public void shouldRequestPasswordAfterOttOnlyAuthentication() throws Exception {
        var profileService = MvcInitializer.rootApplicationContext.getBean(UserProfileService.class);
        var tokenService = MvcInitializer.rootApplicationContext.getBean(TokenService.class);
        var username = "mylonglongname@gmail.com";
        var profile = profileService.getByLogin(username);
        var previousToken = profile.getConfirmUuid();
        var previouslyConfirmed = profile.isConfirmed();
        var token = tokenService.generate(new GenerateOneTimeTokenRequest(username)).getTokenValue();

        try {
            var result = mockMvc.perform(MockMvcRequestBuilders.post("/login/ott")
                                    .with(csrf())
                                    .param("token", token))
                                .andExpect(MockMvcResultMatchers.status().is3xxRedirection())
                                .andExpect(authenticated().withUsername(username)
                                        .withAuthentication(this::assertOttOnlyAuthority))
                                .andReturn();

            var session = (MockHttpSession) result.getRequest().getSession(false);
            Assertions.assertNotNull(session);
            mockMvc.perform(MockMvcRequestBuilders.get("/")
                            .session(session)
                            .accept(MediaType.TEXT_HTML))
                   .andExpect(MockMvcResultMatchers.status().is3xxRedirection())
                   .andExpect(MockMvcResultMatchers.redirectedUrl(
                           "/signin?factor.type=password&factor.reason=missing"));
        } finally {
            profile = profileService.getByLogin(username);
            profile.setConfirmUuid(previousToken);
            profile.setConfirmed(previouslyConfirmed);
            profileService.update(profile);
        }
    }

    @Test
    public void shouldRequestOttAfterPasswordOnlyAuthentication() throws Exception {
        var username = "mylonglongname@gmail.com";
        var passwordAuthority = FactorGrantedAuthority.fromAuthority(FactorGrantedAuthority.PASSWORD_AUTHORITY);

        mockMvc.perform(MockMvcRequestBuilders.get("/")
                        .with(user(username).authorities(passwordAuthority))
                        .accept(MediaType.TEXT_HTML))
               .andExpect(MockMvcResultMatchers.status().is3xxRedirection())
               .andExpect(MockMvcResultMatchers.redirectedUrl(
                       "/signin_ott?factor.type=ott&factor.reason=missing"));
    }

    @Test
    public void shouldForbidAdminPageForOrdinaryUser() throws Exception {
        var passwordAuthority = FactorGrantedAuthority.fromAuthority(FactorGrantedAuthority.PASSWORD_AUTHORITY);
        var ottAuthority = FactorGrantedAuthority.fromAuthority(FactorGrantedAuthority.OTT_AUTHORITY);

        mockMvc.perform(MockMvcRequestBuilders.get("/admin")
                        .with(user("ordinary@example.com").authorities(passwordAuthority, ottAuthority)))
               .andExpect(MockMvcResultMatchers.status().isForbidden())
               .andExpect(MockMvcResultMatchers.forwardedUrl("/forbidden"));
    }

    @Test
    public void shouldRenderAdminPageForAdministrator() throws Exception {
        var passwordAuthority = FactorGrantedAuthority.fromAuthority(FactorGrantedAuthority.PASSWORD_AUTHORITY);
        var ottAuthority = FactorGrantedAuthority.fromAuthority(FactorGrantedAuthority.OTT_AUTHORITY);
        var adminAuthority = new SimpleGrantedAuthority("ROLE_ADMIN");

        mockMvc.perform(MockMvcRequestBuilders.get("/admin")
                        .with(user("admin@example.com")
                                .authorities(adminAuthority, passwordAuthority, ottAuthority)))
               .andExpect(MockMvcResultMatchers.status().isOk())
               .andExpect(result -> Assertions.assertTrue(
                       result.getResponse().getContentAsString().contains("admin@example.com")));
    }
    
    @SuppressWarnings("resource")
    @Test
    public void shouldServeSignInOverHttp() throws InterruptedException, IOException {
        var port = MvcInitializer.rootApplicationContext.getEnvironment().getProperty("webapp.port", "28787");
        var request = HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port + "/signin")).build();
        int statusCode = HttpClient.newHttpClient().send(request, BodyHandlers.discarding()).statusCode();
        
        Assertions.assertEquals(HttpStatus.OK.value(), statusCode);
    }

    private void assertMvcOnlyFilter(FilterChainProxy securityFilterChain, Class<?> filterType) {
        Assertions.assertTrue(hasFilter(securityFilterChain, "/", filterType), filterType.getSimpleName());
        Assertions.assertFalse(hasFilter(securityFilterChain, "/api/document/1", filterType), filterType.getSimpleName());
    }

    private boolean hasFilter(FilterChainProxy securityFilterChain, String path, Class<?> filterType) {
        return securityFilterChain.getFilters(path).stream().anyMatch(filterType::isInstance);
    }

    private void assertMfaAuthorities(Authentication authentication) {
        var authorities = authentication.getAuthorities().stream()
                .map(GrantedAuthority::getAuthority)
                .toList();
        Assertions.assertTrue(authorities.contains(FactorGrantedAuthority.PASSWORD_AUTHORITY));
        Assertions.assertTrue(authorities.contains(FactorGrantedAuthority.OTT_AUTHORITY));
    }

    private void assertPasswordOnlyAuthority(Authentication authentication) {
        var authorities = authentication.getAuthorities().stream()
                .map(GrantedAuthority::getAuthority)
                .toList();
        Assertions.assertTrue(authorities.contains(FactorGrantedAuthority.PASSWORD_AUTHORITY));
        Assertions.assertFalse(authorities.contains(FactorGrantedAuthority.OTT_AUTHORITY));
    }

    private void assertOttOnlyAuthority(Authentication authentication) {
        var authorities = authentication.getAuthorities().stream()
                .map(GrantedAuthority::getAuthority)
                .toList();
        Assertions.assertFalse(authorities.contains(FactorGrantedAuthority.PASSWORD_AUTHORITY));
        Assertions.assertTrue(authorities.contains(FactorGrantedAuthority.OTT_AUTHORITY));
    }
}
