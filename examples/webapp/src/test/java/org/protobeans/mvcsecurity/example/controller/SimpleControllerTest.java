package org.protobeans.mvcsecurity.example.controller;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse.BodyHandlers;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.List;
import java.util.Set;

import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.protobeans.client.ApiExchange;
import org.protobeans.client.model.Document;
import org.protobeans.exchange.ExchangeFactory;
import org.protobeans.exchange.exception.NotFoundException;
import org.protobeans.exchange.exception.RestResultException;
import org.protobeans.mvc.config.MvcInitializer;
import org.protobeans.security.service.ProfileService;
import org.protobeans.security.service.ProtobeansUserDetailsService;
import org.protobeans.webapp.example.Main;
import org.protobeans.webapp.example.entity.UserProfile;
import org.protobeans.webapp.example.security.TokenService;
import org.protobeans.webapp.example.service.UserProfileService;
import org.springframework.core.convert.ConversionService;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.authentication.ott.GenerateOneTimeTokenRequest;
import org.springframework.security.authentication.ott.OneTimeTokenAuthentication;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.FactorGrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextImpl;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.authentication.ott.GenerateOneTimeTokenFilter;
import org.springframework.security.web.authentication.ott.OneTimeTokenAuthenticationFilter;
import org.springframework.security.web.authentication.rememberme.TokenBasedRememberMeServices;
import org.springframework.security.web.authentication.ui.DefaultOneTimeTokenSubmitPageGeneratingFilter;
import org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers;
import org.springframework.security.web.FilterChainProxy;
import org.springframework.session.SessionRepository;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.ContextConfiguration;
import org.springframework.test.context.junit.jupiter.SpringExtension;
import org.springframework.test.context.web.WebAppConfiguration;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders;
import org.springframework.test.web.servlet.result.MockMvcResultMatchers;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;
import tools.jackson.databind.json.JsonMapper;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.authentication;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.security.test.web.servlet.response.SecurityMockMvcResultMatchers.authenticated;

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
        mockMvc.perform(MockMvcRequestBuilders.get("/signin"))
               .andExpect(MockMvcResultMatchers.status().isOk())
               .andExpect(result -> Assertions.assertFalse(
                       result.getResponse().getContentAsString().contains("name=\"rememberMe\"")));
    }

    @Test
    public void shouldServeSwaggerUiAndDocumentApiWithoutLogin() throws Exception {
        mockMvc.perform(MockMvcRequestBuilders.get("/swagger-ui.html"))
               .andExpect(MockMvcResultMatchers.status().is3xxRedirection())
               .andExpect(MockMvcResultMatchers.redirectedUrl("/swagger-ui/index.html"));

        mockMvc.perform(MockMvcRequestBuilders.get("/swagger-ui/index.html"))
               .andExpect(MockMvcResultMatchers.status().isOk())
               .andExpect(result -> Assertions.assertTrue(
                       result.getResponse().getContentAsString().contains("swagger-initializer.js")));

        var mapper = MvcInitializer.rootApplicationContext.getBean(JsonMapper.class);
        var config = mockMvc.perform(MockMvcRequestBuilders.get("/v3/api-docs/swagger-config"))
                            .andExpect(MockMvcResultMatchers.status().isOk())
                            .andReturn().getResponse();
        Assertions.assertEquals("/v3/api-docs", mapper.readTree(config.getContentAsByteArray()).path("url").asString());

        var docs = mockMvc.perform(MockMvcRequestBuilders.get("/v3/api-docs"))
                          .andExpect(MockMvcResultMatchers.status().isOk())
                          .andReturn().getResponse();
        var paths = mapper.readTree(docs.getContentAsByteArray()).path("paths");
        Assertions.assertTrue(paths.path("/api/documents/getDocument").has("get"));
        Assertions.assertTrue(paths.path("/api/documents/saveDocument").has("post"));
    }

    @Test
    public void shouldPersistProfilesAndPasswordChanges() {
        var context = MvcInitializer.rootApplicationContext;
        var profileService = context.getBean(UserProfileService.class);
        var passwordEncoder = context.getBean(PasswordEncoder.class);
        var transactionTemplate = context.getBean(TransactionTemplate.class);
        var login = "mybatis-profile@example.com";

        transactionTemplate.executeWithoutResult(status -> {
            var admin = profileService.getByLogin("mylonglongname@gmail.com");
            Assertions.assertEquals(Set.of("ROLE_ADMIN"), admin.getRoles());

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

        Assertions.assertNull(profileService.getByLogin(login));
    }

    @Test
    public void shouldPostOttFormToStandardAuthenticationEndpoint() throws Exception {
        var passwordAuthority = FactorGrantedAuthority.fromAuthority(FactorGrantedAuthority.PASSWORD_AUTHORITY);
        mockMvc.perform(MockMvcRequestBuilders.get("/signin_ott")
                        .with(user("mylonglongname@gmail.com").authorities(passwordAuthority)))
               .andExpect(MockMvcResultMatchers.status().isOk())
               .andExpect(result -> Assertions.assertTrue(
                       result.getResponse().getContentAsString().contains("action=\"/login/ott\"")));
    }

    @Test
    public void shouldReturnToOttFormAfterInvalidOrBlankToken() throws Exception {
        var username = "mylonglongname@gmail.com";
        var passwordAuthority = FactorGrantedAuthority.fromAuthority(FactorGrantedAuthority.PASSWORD_AUTHORITY);

        for (var code : List.of("invalid-token", "", "  ")) {
            var failure = mockMvc.perform(MockMvcRequestBuilders.post("/login/ott")
                            .with(user(username).authorities(passwordAuthority))
                            .with(csrf())
                            .param("token", code))
                   .andExpect(MockMvcResultMatchers.status().is3xxRedirection())
                   .andExpect(MockMvcResultMatchers.redirectedUrl("/signin_ott?error"))
                   .andExpect(authenticated().withUsername(username)
                           .withAuthentication(this::assertPasswordOnlyAuthority))
                   .andReturn();

            var session = (MockHttpSession) failure.getRequest().getSession(false);
            Assertions.assertNotNull(session);
            mockMvc.perform(MockMvcRequestBuilders.get("/signin_ott").session(session).queryParam("error", ""))
                   .andExpect(MockMvcResultMatchers.status().isOk())
                   .andExpect(result -> Assertions.assertTrue(result.getResponse()
                           .getContentAsString(StandardCharsets.UTF_8).contains("Неверный одноразовый токен")));
        }
    }

    @Test
    public void shouldShowExpiredPageForInvalidEmailSignInCode() throws Exception {
        mockMvc.perform(MockMvcRequestBuilders.get("/email_signin").queryParam("uuid", "invalid-token"))
               .andExpect(MockMvcResultMatchers.status().isOk())
               .andExpect(result -> Assertions.assertEquals("/expired_link", result.getModelAndView().getViewName()));
    }

    @Test
    public void shouldRoundTripSessionAuthenticationWithoutPasswords() {
        var conversion = MvcInitializer.rootApplicationContext
                .getBean("springSessionConversionService", ConversionService.class);
        var profile = new UserProfile();
        profile.setEmail("session@example.org");
        var inputPassword = "example-password-input";
        var passwordHash = "example-password-hash";
        profile.setPassword(passwordHash);
        var issuedAt = Instant.parse("2026-01-01T00:00:00Z");
        var password = FactorGrantedAuthority.withAuthority(FactorGrantedAuthority.PASSWORD_AUTHORITY)
                .issuedAt(issuedAt).build();
        var ott = FactorGrantedAuthority.withAuthority(FactorGrantedAuthority.OTT_AUTHORITY).issuedAt(issuedAt).build();

        for (var authentication : List.of(
                UsernamePasswordAuthenticationToken.authenticated(profile, inputPassword, List.of(password)),
                new OneTimeTokenAuthentication(profile, List.of(ott)))) {
            var bytes = conversion.convert(new SecurityContextImpl(authentication), byte[].class);
            Assertions.assertNotNull(bytes);
            var json = new String(bytes, StandardCharsets.UTF_8);
            Assertions.assertFalse(json.contains(inputPassword));
            Assertions.assertFalse(json.contains(passwordHash));

            var restored = Assertions.assertInstanceOf(SecurityContext.class, conversion.convert(bytes, Object.class))
                    .getAuthentication();
            Assertions.assertEquals(authentication.getClass(), restored.getClass());
            Assertions.assertEquals(profile.getLogin(), restored.getName());
            Assertions.assertEquals(authentication.getAuthorities(), restored.getAuthorities());
        }
    }

    @Test
    @Transactional
    public void shouldEraseCredentialsWithoutBreakingRepeatLogin() {
        var manager = MvcInitializer.rootApplicationContext.getBean(AuthenticationManager.class);
        for (int i = 0; i < 2; i++) {
            var auth = manager.authenticate(UsernamePasswordAuthenticationToken.unauthenticated(
                    "mylonglongname@gmail.com", "123456"));
            assertPasswordOnlyAuthority(auth);
            assertCredentialsErased(auth);
        }
    }

    @Test
    @Transactional
    public void shouldCheckCurrentPasswordWithoutSessionHash() throws Exception {
        var profiles = MvcInitializer.rootApplicationContext.getBean(UserProfileService.class);
        var profile = profiles.createAndSave("change-password@example.com", "original", "Test", true);
        profile.eraseCredentials();
        var auth = new OneTimeTokenAuthentication(profile, List.of(
                FactorGrantedAuthority.fromAuthority(FactorGrantedAuthority.PASSWORD_AUTHORITY),
                FactorGrantedAuthority.fromAuthority(FactorGrantedAuthority.OTT_AUTHORITY)));

        for (var oldPassword : List.of("wrong", " ", "original")) {
            var result = mockMvc.perform(MockMvcRequestBuilders.post("/change_password")
                            .with(authentication(auth)).with(csrf())
                            .param("oldPassword", oldPassword)
                            .param("password", "updated")
                            .param("confirmPassword", "updated"))
                   .andReturn();
            Assertions.assertEquals(oldPassword.equals("original") ? "/change_success" : "/change_password",
                    result.getModelAndView().getViewName());
        }
        var encoder = MvcInitializer.rootApplicationContext.getBean(PasswordEncoder.class);
        Assertions.assertTrue(encoder.matches("updated", profiles.getByLogin(profile.getLogin()).getPassword()));
    }

    @Test
    public void shouldIssueFallbackRememberMeCookieOnlyWithPassword() {
        var context = MvcInitializer.rootApplicationContext;
        var rememberMe = context.getBean(TokenBasedRememberMeServices.class);
        var userDetails = new ProtobeansUserDetailsService(context.getBean(ProfileService.class))
                .loadUserByUsername("mylonglongname@gmail.com");
        var ottAuthority = FactorGrantedAuthority.fromAuthority(FactorGrantedAuthority.OTT_AUTHORITY);
        var passwordAuthority = FactorGrantedAuthority.fromAuthority(FactorGrantedAuthority.PASSWORD_AUTHORITY);
        var request = new MockHttpServletRequest();
        request.setParameter("remember-me", "true");

        var ottOnlyResponse = new MockHttpServletResponse();
        rememberMe.loginSuccess(request, ottOnlyResponse, new OneTimeTokenAuthentication(userDetails, Set.of(ottAuthority)));
        Assertions.assertNull(ottOnlyResponse.getCookie("remember-me"));

        var bothFactorsResponse = new MockHttpServletResponse();
        var bothFactors = new OneTimeTokenAuthentication(userDetails, Set.of(ottAuthority, passwordAuthority));
        bothFactors.eraseCredentials();
        assertCredentialsErased(bothFactors);
        rememberMe.loginSuccess(request, bothFactorsResponse, bothFactors);
        var cookie = bothFactorsResponse.getCookie("remember-me");
        Assertions.assertNotNull(cookie);
        var returning = new MockHttpServletRequest();
        returning.setCookies(cookie);
        var restored = rememberMe.autoLogin(returning, new MockHttpServletResponse());
        Assertions.assertNotNull(restored);
        Assertions.assertEquals(userDetails.getUsername(), restored.getName());
        assertPasswordOnlyAuthority(restored);
    }

    @Test
    public void shouldCompletePasswordAndOneTimeTokenLoginFlow() throws Exception {
        completePasswordAndOneTimeTokenLoginFlow(false);
    }

    @Test
    public void shouldRememberLoginOnlyAfterBothFactors() throws Exception {
        completePasswordAndOneTimeTokenLoginFlow(true);
    }

    private void completePasswordAndOneTimeTokenLoginFlow(boolean rememberMe) throws Exception {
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
                    .andExpect(MockMvcResultMatchers.cookie().doesNotExist("remember-me"))
                    .andExpect(authenticated().withUsername(username)
                            .withAuthentication(this::assertPasswordOnlyAuthority))
                    .andReturn();

            var session = (MockHttpSession) passwordResult.getRequest().getSession(false);
            Assertions.assertNotNull(session);
            var originalSessionTimeout = session.getMaxInactiveInterval();
            var tokenGeneratedByPasswordForm = profileService.getByLogin(username).getConfirmUuid();
            Assertions.assertNotEquals(previousToken, tokenGeneratedByPasswordForm);

            mockMvc.perform(MockMvcRequestBuilders.get("/")
                            .session(session)
                            .accept(MediaType.TEXT_HTML))
                   .andExpect(MockMvcResultMatchers.status().is3xxRedirection())
                   .andExpect(MockMvcResultMatchers.redirectedUrl(
                           "/signin_ott?factor.type=ott&factor.reason=missing"));

            mockMvc.perform(MockMvcRequestBuilders.get("/signin_ott").session(session))
                   .andExpect(MockMvcResultMatchers.status().isOk())
                   .andExpect(result -> Assertions.assertTrue(
                           result.getResponse().getContentAsString().contains("name=\"remember-me\"")));

            var ottRequest = MockMvcRequestBuilders.post("/login/ott")
                    .session(session)
                    .with(csrf())
                    .param("token", tokenGeneratedByPasswordForm);
            if (rememberMe) {
                ottRequest.param("remember-me", "true");
            }
            mockMvc.perform(ottRequest)
                   .andExpect(MockMvcResultMatchers.status().is3xxRedirection())
                   .andExpect(authenticated().withUsername(username)
                           .withAuthentication(this::assertMfaAuthorities));

            Assertions.assertEquals(rememberMe ? Duration.ofDays(30).toSeconds() : originalSessionTimeout,
                    session.getMaxInactiveInterval());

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
    public void shouldNotGenerateOneTimeTokenForPasswordAuthenticatedUser() throws Exception {
        var profileService = MvcInitializer.rootApplicationContext.getBean(UserProfileService.class);
        var username = "mylonglongname@gmail.com";
        var previousToken = profileService.getByLogin(username).getConfirmUuid();
        var passwordAuthority = FactorGrantedAuthority.fromAuthority(FactorGrantedAuthority.PASSWORD_AUTHORITY);

        mockMvc.perform(MockMvcRequestBuilders.post("/ott/generate")
                        .with(user(username).authorities(passwordAuthority))
                        .with(csrf())
                        .param("username", username)
                        .accept(MediaType.TEXT_HTML))
               .andExpect(MockMvcResultMatchers.status().is3xxRedirection());

        Assertions.assertEquals(previousToken, profileService.getByLogin(username).getConfirmUuid());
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
                   .andExpect(MockMvcResultMatchers.redirectedUrl("/signin_ott?error"))
                   .andExpect(authenticated().withUsername(username)
                           .withAuthentication(this::assertPasswordOnlyAuthority));
        } finally {
            profile = profileService.getByLogin(username);
            profile.setConfirmUuid(previousToken);
            profile.setConfirmed(previouslyConfirmed);
            profileService.update(profile);
        }
    }

    @Test
    public void shouldRequirePasswordForOttFormAndProtectedPages() throws Exception {
        mockMvc.perform(MockMvcRequestBuilders.get("/signin_ott"))
               .andExpect(MockMvcResultMatchers.status().is3xxRedirection())
               .andExpect(MockMvcResultMatchers.redirectedUrl("/signin"));
        var failure = mockMvc.perform(MockMvcRequestBuilders.post("/login/ott")
                        .with(csrf())
                        .param("token", "invalid-token"))
               .andExpect(MockMvcResultMatchers.status().is3xxRedirection())
               .andExpect(MockMvcResultMatchers.redirectedUrl("/signin_ott?error"))
               .andReturn();
        var retrySession = (MockHttpSession) failure.getRequest().getSession(false);
        Assertions.assertNotNull(retrySession);
        mockMvc.perform(MockMvcRequestBuilders.get("/signin_ott").session(retrySession).queryParam("error", ""))
               .andExpect(MockMvcResultMatchers.status().is3xxRedirection())
               .andExpect(MockMvcResultMatchers.redirectedUrl("/signin"));

        var profileService = MvcInitializer.rootApplicationContext.getBean(UserProfileService.class);
        var tokenService = MvcInitializer.rootApplicationContext.getBean(TokenService.class);
        var username = "mylonglongname@gmail.com";
        var profile = profileService.getByLogin(username);
        var previousToken = profile.getConfirmUuid();
        var previouslyConfirmed = profile.isConfirmed();
        var token = tokenService.generate(new GenerateOneTimeTokenRequest(username)).getTokenValue();

        try {
            var result = mockMvc.perform(MockMvcRequestBuilders.post("/login/ott")
                            .session(retrySession)
                            .with(csrf())
                            .param("token", token)
                            .param("remember-me", "true"))
                   .andExpect(MockMvcResultMatchers.status().is3xxRedirection())
                   .andExpect(authenticated().withUsername(username).withAuthentication(authentication -> {
                       var authorities = authentication.getAuthorities().stream()
                               .map(GrantedAuthority::getAuthority).toList();
                       Assertions.assertTrue(authorities.contains(FactorGrantedAuthority.OTT_AUTHORITY));
                       Assertions.assertFalse(authorities.contains(FactorGrantedAuthority.PASSWORD_AUTHORITY));
                   }))
                   .andReturn();
            Assertions.assertNotEquals(token, profileService.getByLogin(username).getConfirmUuid());

            var session = (MockHttpSession) result.getRequest().getSession(false);
            Assertions.assertNotNull(session);
            mockMvc.perform(MockMvcRequestBuilders.get("/").session(session).accept(MediaType.TEXT_HTML))
                   .andExpect(MockMvcResultMatchers.status().is3xxRedirection())
                   .andExpect(MockMvcResultMatchers.redirectedUrl("/signin?factor.type=password&factor.reason=missing"));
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
    private String webappUrl() {
        var port = MvcInitializer.rootApplicationContext.getEnvironment().getProperty("webapp.port", "28787");
        return "http://127.0.0.1:" + port;
    }

    @Test
    public void shouldMapDocumentApiResponsesToClientExceptions() {
        var factory = new ExchangeFactory();
        var api = factory.create(webappUrl(), ApiExchange.class, "mylonglongname@gmail.com", "123456");
        Assertions.assertEquals("1", api.getDocument("1").getContent());

        var invalid = Assertions.assertThrows(RestResultException.class, () -> api.saveDocument(new Document("")));
        Assertions.assertEquals(HttpStatus.BAD_REQUEST, invalid.getHttpStatus());
        Assertions.assertFalse(invalid.getRestResult().getFieldErrors().isEmpty());

        var missing = Assertions.assertThrows(NotFoundException.class, () -> api.getDocument("123"));
        Assertions.assertEquals("Документ не найден", missing.getMessage());
        Assertions.assertThrows(AccessDeniedException.class, api::superSecuredMethod);

        var unauthorized = factory.create(webappUrl(), ApiExchange.class, "fake_name", "fake_password");
        Assertions.assertThrows(BadCredentialsException.class, () -> unauthorized.getDocument("1"));
    }

    @Test
    public void shouldStoreTheHttpSessionInPostgreSql() throws InterruptedException, IOException {
        var request = HttpRequest.newBuilder(URI.create(webappUrl() + "/signin")).build();
        var response = HttpClient.newHttpClient().send(request, BodyHandlers.discarding());

        Assertions.assertEquals(HttpStatus.OK.value(), response.statusCode());
        var cookie = response.headers().allValues("Set-Cookie").stream()
                .filter(value -> value.startsWith("SESSION="))
                .findFirst().orElseThrow();
        var encodedId = cookie.split(";", 2)[0].substring("SESSION=".length());
        var id = new String(Base64.getDecoder().decode(encodedId), StandardCharsets.UTF_8);
        var sessions = MvcInitializer.rootApplicationContext.getBean(SessionRepository.class);

        Assertions.assertNotNull(sessions.findById(id));
        sessions.deleteById(id);
    }

    private void assertMvcOnlyFilter(FilterChainProxy securityFilterChain, Class<?> filterType) {
        Assertions.assertTrue(hasFilter(securityFilterChain, "/", filterType), filterType.getSimpleName());
        Assertions.assertFalse(hasFilter(securityFilterChain, "/api/document/1", filterType), filterType.getSimpleName());
    }

    private boolean hasFilter(FilterChainProxy securityFilterChain, String path, Class<?> filterType) {
        return securityFilterChain.getFilters(path).stream().anyMatch(filterType::isInstance);
    }

    private void assertCredentialsErased(Authentication authentication) {
        var profile = Assertions.assertInstanceOf(UserProfile.class, authentication.getPrincipal());
        Assertions.assertTrue(authentication.getCredentials() == null, "Authentication retained credentials");
        Assertions.assertTrue(profile.getPassword() == null, "Principal retained the password hash");
    }

    private void assertMfaAuthorities(Authentication authentication) {
        assertCredentialsErased(authentication);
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

}
