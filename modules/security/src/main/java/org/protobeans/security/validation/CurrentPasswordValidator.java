package org.protobeans.security.validation;

import org.protobeans.security.service.ProfileService;
import org.protobeans.security.service.SecurityService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.crypto.password.PasswordEncoder;

import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;

public class CurrentPasswordValidator implements ConstraintValidator<CurrentPassword, String> {
    @Autowired SecurityService securityService;
    
    @Autowired PasswordEncoder passwordEncoder;

    @Autowired ProfileService profileService;
    
    @Override
    public void initialize(CurrentPassword constraintAnnotation) {
        //empty
    }

    @Override
    public boolean isValid(String password, ConstraintValidatorContext context) {
        if (password == null || password.trim().isEmpty()) return true;
        
        var currentUser = securityService.getCurrentUser();
        if (currentUser == null) {
            return false;
        }
        var profile = profileService.getByLogin(currentUser.getLogin());
        return profile != null && profile.getPassword() != null
                && passwordEncoder.matches(password, profile.getPassword());
    }
}
