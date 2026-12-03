package org.protobeans.webapp.example.security;

import org.protobeans.security.model.AuthenticationProviderWrapper;
import org.protobeans.security.service.ProfileService;
import org.protobeans.security.service.ProtobeansUserDetailsService;
import org.springframework.security.authentication.AuthenticationProvider;
import org.springframework.security.authentication.ott.OneTimeTokenAuthenticationProvider;
import org.springframework.stereotype.Component;

@Component
public class TokenAuthenticationProviderWrapper implements AuthenticationProviderWrapper {
    private final AuthenticationProvider provider;

    public TokenAuthenticationProviderWrapper(ProfileService profileService, TokenService tokenService) {
        this.provider = new OneTimeTokenAuthenticationProvider(
                tokenService, new ProtobeansUserDetailsService(profileService));
    }
    
    @Override
    public AuthenticationProvider getProvider() {
        return this.provider;
    }
}
