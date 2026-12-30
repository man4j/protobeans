package org.protobeans.webapp.example.service;

import java.util.Arrays;
import java.util.UUID;

import org.protobeans.postgresql.annotation.WithTransaction;
import org.protobeans.security.model.AbstractProfile;
import org.protobeans.security.service.ProfileService;
import org.protobeans.webapp.example.entity.UserProfile;
import org.protobeans.webapp.example.repository.UserProfileMapper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

@Service
public class UserProfileService implements ProfileService {
    @Autowired
    private PasswordEncoder passwordEncoder;
    
    @Autowired
    private UserProfileMapper userProfileMapper;
    
    @WithTransaction(readOnly=true)
    @Override
    public UserProfile getByLogin(String login) {
        // Spring Security clears the password on login. Keep the MyBatis session cache intact.
        var profile = userProfileMapper.findByEmail(login);
        return profile == null ? null : new UserProfile(profile);
    }
    
    @WithTransaction(readOnly=true)
    public UserProfile getByToken(String token) {
        return userProfileMapper.findByConfirmUuid(token);
    }

    @WithTransaction
    @Override
    public UserProfile update(AbstractProfile profile) {
        var userProfile = (UserProfile) profile;
        if (userProfileMapper.update(userProfile) == 0) {
            throw new UsernameNotFoundException(userProfile.getLogin());
        }
        return userProfile;
    }
    
    @WithTransaction
    public void updatePassword(String login, String newPassword) {
        if (userProfileMapper.updatePassword(login, passwordEncoder.encode(newPassword)) == 0) {
            throw new UsernameNotFoundException(login);
        }
    }

    @WithTransaction
    public UserProfile createAndSave(String login, String password, String userName, boolean isConfirmed, String... roles) {
        UserProfile p = new UserProfile();
        
        p.setEmail(login);
        p.setPassword(passwordEncoder.encode(password));
        p.setUserName(userName);
        p.setConfirmUuid(UUID.randomUUID().toString());
        p.setConfirmed(isConfirmed);
        p.getRoles().addAll(Arrays.asList(roles));
        
        userProfileMapper.insert(p);
        
        return p;
    }
}
