package org.protobeans.webapp.example.config;

import java.io.IOException;

import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.ott.InvalidOneTimeTokenException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.core.authority.FactorGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.DefaultRedirectStrategy;
import org.springframework.security.web.authentication.AuthenticationFailureHandler;
import org.springframework.security.web.util.matcher.RequestMatcher;
import org.springframework.util.StringUtils;
import org.springframework.web.filter.OncePerRequestFilter;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

final class OttRetryFilter extends OncePerRequestFilter implements AuthenticationFailureHandler {
    private static final String PASSWORD_AUTHENTICATION = OttRetryFilter.class.getName() + ".passwordAuthentication";

    private final RequestMatcher ottRequest;
    private final String failureUrl;
    private final DefaultRedirectStrategy redirect = new DefaultRedirectStrategy();

    OttRetryFilter(RequestMatcher ottRequest, String failureUrl) {
        this.ottRequest = ottRequest;
        this.failureUrl = failureUrl;
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        return !ottRequest.matches(request);
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        if (!StringUtils.hasText(request.getParameter("token"))) {
            redirect.sendRedirect(request, response, failureUrl);
            return;
        }

        // Spring очищает контекст при ошибке кода. Сохраняем проверенный фактор на время запроса.
        var authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication != null && authentication.isAuthenticated() && authentication.getAuthorities().stream()
                .anyMatch(authority -> FactorGrantedAuthority.PASSWORD_AUTHORITY.equals(authority.getAuthority()))) {
            request.setAttribute(PASSWORD_AUTHENTICATION, authentication);
        }
        chain.doFilter(request, response);
    }

    @Override
    public void onAuthenticationFailure(HttpServletRequest request, HttpServletResponse response,
                                        AuthenticationException failure) throws IOException {
        if ((failure instanceof InvalidOneTimeTokenException || failure instanceof BadCredentialsException)
                && request.getAttribute(PASSWORD_AUTHENTICATION) instanceof Authentication authentication) {
            SecurityContextHolder.getContext().setAuthentication(authentication);
        }
        // Форма читает ?error из URL. Это избавляет от сериализации исключения в JDBC-сессии.
        redirect.sendRedirect(request, response, failureUrl);
    }
}
