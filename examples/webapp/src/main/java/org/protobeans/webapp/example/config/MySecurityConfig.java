package org.protobeans.webapp.example.config;

import org.protobeans.security.config.ProtobeansSecurityCustomizer;
import org.protobeans.security.model.AuthenticationProviderWrapper;
import org.protobeans.security.service.ProfileService;
import org.protobeans.security.service.ProtobeansUserDetailsService;
import org.protobeans.webapp.example.security.TokenService;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.authentication.ott.OneTimeTokenAuthenticationProvider;
import org.springframework.security.config.annotation.authorization.EnableMultiFactorAuthentication;
import org.springframework.security.core.authority.FactorGrantedAuthority;
import org.springframework.security.web.authentication.LoginUrlAuthenticationEntryPoint;
import org.springframework.security.web.authentication.ott.OneTimeTokenAuthenticationFilter;
import org.springframework.security.web.servlet.util.matcher.PathPatternRequestMatcher;

@Configuration
@EnableMultiFactorAuthentication(authorities = {FactorGrantedAuthority.PASSWORD_AUTHORITY, FactorGrantedAuthority.OTT_AUTHORITY})
public class MySecurityConfig {
    private static final String OTT_LOGIN_PAGE = "/signin_ott";
    private static final String OTT_PROCESSING_URL = "/login/ott";

    @Bean
    AuthenticationProviderWrapper tokenAuthenticationProvider(ProfileService profileService, TokenService tokenService) {
        // Регистрацией провайдера управляет конфигурация безопасности ProtoBeans.
        var provider = new OneTimeTokenAuthenticationProvider(
                tokenService, new ProtobeansUserDetailsService(profileService));
        return () -> provider;
    }

    @Bean
    ProtobeansSecurityCustomizer myCustomizer(TokenService tokenService,
                                              AuthenticationProviderWrapper tokenAuthenticationProvider) {
        return http -> {
            var ottRequest = http.getSharedObject(PathPatternRequestMatcher.Builder.class)
                    .matcher(HttpMethod.POST, OTT_PROCESSING_URL);
            var ottRetry = new OttRetryFilter(ottRequest, OTT_LOGIN_PAGE + "?error");

            http.addFilterBefore(ottRetry, OneTimeTokenAuthenticationFilter.class)
                // Парольный вход кастомный, поэтому formLogin() не может сам зарегистрировать этот MFA entry point.
                .exceptionHandling(exceptions -> exceptions.defaultDeniedHandlerForMissingAuthority(
                        new LoginUrlAuthenticationEntryPoint("/signin"), FactorGrantedAuthority.PASSWORD_AUTHORITY))
                .oneTimeTokenLogin(ott -> ott.loginPage(OTT_LOGIN_PAGE)
                        // loginPage(...) также меняет processing URL, поэтому явно сохраняем стандартный endpoint.
                        .loginProcessingUrl(OTT_PROCESSING_URL)
                        .failureHandler(ottRetry)
                        // Форму ввода кода отображает приложение.
                        .showDefaultSubmitPage(false)
                        .tokenService(tokenService)
                        .authenticationProvider(tokenAuthenticationProvider.getProvider())
                        // SignInController выпускает код после проверки пароля. null отключает выпуск через /ott/generate.
                        .generateRequestResolver(_ -> null)
                        // Spring Security требует обработчик успеха при настройке OTT даже при отключённом выпуске.
                        .tokenGenerationSuccessHandler((_, _, _) -> { /* empty */}));
        };
    }
}
