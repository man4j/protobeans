package org.protobeans.webapp.example.controller;

import org.protobeans.security.annotation.Anonymous;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Lazy;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.ott.InvalidOneTimeTokenException;
import org.springframework.security.authentication.ott.OneTimeTokenAuthenticationToken;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;

@Controller
@RequestMapping("/email_signin")
@Anonymous("/email_signin")
public class EmailSigninController {
    @Lazy
    @Autowired AuthenticationManager authenticationManager;
    
    @GetMapping
    String signin(@RequestParam String uuid) {
        try {
            authenticationManager.authenticate(new OneTimeTokenAuthenticationToken(uuid));

            return "/email_confirmed";
        } catch (BadCredentialsException | InvalidOneTimeTokenException _) {
            return "/expired_link";
        }
    }
}
