package org.protobeans.webapp.example.config;

import org.protobeans.security.config.ProtobeansSecurityCustomizer;
import org.protobeans.webapp.example.security.TokenAuthenticationProviderWrapper;
import org.protobeans.webapp.example.security.TokenService;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.authentication.ott.GenerateOneTimeTokenRequest;
import org.springframework.security.config.annotation.authorization.EnableMultiFactorAuthentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.FactorGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.authentication.LoginUrlAuthenticationEntryPoint;

import jakarta.servlet.http.HttpServletResponse;

@Configuration
@EnableMultiFactorAuthentication(authorities = {FactorGrantedAuthority.PASSWORD_AUTHORITY, FactorGrantedAuthority.OTT_AUTHORITY})
public class MySecurityConfig {
    @Bean
    ProtobeansSecurityCustomizer myCustomizer(TokenService tokenService,
                                              TokenAuthenticationProviderWrapper authenticationProvider) {
        return http -> http
                // Парольный вход кастомный, поэтому formLogin() не может сам зарегистрировать этот MFA entry point.
                .exceptionHandling(exceptions -> 
                    exceptions.defaultDeniedHandlerForMissingAuthority(new LoginUrlAuthenticationEntryPoint("/signin"),
                                                                       FactorGrantedAuthority.PASSWORD_AUTHORITY))
                .oneTimeTokenLogin(ott -> 
                    ott.loginPage("/signin_ott")
                        // loginPage(...) также меняет processing URL, поэтому явно сохраняем стандартный endpoint.
                        .loginProcessingUrl("/login/ott")
                        .failureUrl("/signin_ott?error")
                        // UI остается на стороне приложения; Spring только генерирует и проверяет токены.
                        .showDefaultSubmitPage(false)
                        .tokenService(tokenService)
                        .authenticationProvider(authenticationProvider.getProvider())
                        // AJAX может запросить токен только после ввода пароля. Имя пользователя
                        // берем из сессии, чтобы параметром запроса нельзя было перевыпустить чужой токен.
                        .generateRequestResolver(_ -> {
                            var auth = SecurityContextHolder.getContext().getAuthentication();

                            if (auth == null || !auth.isAuthenticated()
                                    || auth.getAuthorities().stream()
                                           .map(GrantedAuthority::getAuthority)
                                           .noneMatch(FactorGrantedAuthority.PASSWORD_AUTHORITY::equals)) {
                                return null;
                            }

                            return new GenerateOneTimeTokenRequest(auth.getName());
                        })
                        .tokenGenerationSuccessHandler((_, response, oneTimeToken) -> {
                            System.out.println("OTT: " + oneTimeToken.getTokenValue());
                            response.setStatus(HttpServletResponse.SC_NO_CONTENT);
                        }));
    }
}
