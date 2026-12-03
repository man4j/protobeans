package org.protobeans.webapp.example.security;

import java.time.Instant;
import java.util.UUID;

import org.protobeans.webapp.example.service.UserProfileService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.authentication.ott.DefaultOneTimeToken;
import org.springframework.security.authentication.ott.GenerateOneTimeTokenRequest;
import org.springframework.security.authentication.ott.OneTimeToken;
import org.springframework.security.authentication.ott.OneTimeTokenAuthenticationToken;
import org.springframework.security.authentication.ott.OneTimeTokenService;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.FactorGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;

@Service
public class TokenService implements OneTimeTokenService {
    @Autowired UserProfileService profileService;
    
    @Override
    public OneTimeToken generate(GenerateOneTimeTokenRequest request) {
        var userProfile = profileService.getByLogin(request.getUsername());

        if (userProfile == null) {
            throw new UsernameNotFoundException(request.getUsername());
        }

        var tokenValue = UUID.randomUUID().toString();
        userProfile.setConfirmUuid(tokenValue);
        profileService.update(userProfile);
        
        return new DefaultOneTimeToken(tokenValue, request.getUsername(), Instant.MAX);
    }

    @Override
    public OneTimeToken consume(OneTimeTokenAuthenticationToken authenticationToken) {
        var userProfile = profileService.getByToken(authenticationToken.getTokenValue());
        
        if (userProfile == null) {
            return null;
        }

        var currentAuthentication = SecurityContextHolder.getContext().getAuthentication();
        if (currentAuthentication != null
                && currentAuthentication.getAuthorities().stream()
                       .map(GrantedAuthority::getAuthority)
                       .anyMatch(FactorGrantedAuthority.PASSWORD_AUTHORITY::equals)
                && !userProfile.getLogin().equals(currentAuthentication.getName())) {
            return null;
        }
        
        userProfile.setConfirmUuid(UUID.randomUUID().toString());
        userProfile.setConfirmed(true);
        profileService.update(userProfile);
        
        return new DefaultOneTimeToken(authenticationToken.getTokenValue(), userProfile.getEmail(), Instant.MAX);
    }
}
