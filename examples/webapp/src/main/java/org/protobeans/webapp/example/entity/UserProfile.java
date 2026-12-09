package org.protobeans.webapp.example.entity;

import java.util.HashSet;
import java.util.Set;

import org.protobeans.security.model.AbstractProfile;

import lombok.Getter;
import lombok.Setter;

public class UserProfile implements AbstractProfile {
    @Getter
    @Setter
    private String email;
    
    @Getter
    @Setter
    private Set<String> roles = new HashSet<>();

    @Getter
    @Setter
    private String password;
    
    @Getter
    @Setter
    private String confirmUuid;
    
    @Getter
    @Setter
    private boolean confirmed;
    
    @Getter
    @Setter
    private String userName;

    @Override
    public String getLogin() {
        return email;
    }

    @Override
    public String getId() {
        return email;
    }
    
    @Override
    public boolean isEnabled() {
        return isConfirmed();
    }
}
