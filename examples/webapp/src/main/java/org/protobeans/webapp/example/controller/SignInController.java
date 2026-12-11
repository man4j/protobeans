package org.protobeans.webapp.example.controller;

import org.protobeans.security.annotation.PermitAll;
import org.protobeans.security.model.SignInForm;
import org.protobeans.webapp.example.security.TokenService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.authentication.ott.GenerateOneTimeTokenRequest;
import org.springframework.stereotype.Controller;
import org.springframework.validation.BindingResult;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;

@Controller
@RequestMapping(path = "/signin")
@PermitAll("/signin")
@Validated
public class SignInController {
    @Autowired TokenService tokenService;
    
    @GetMapping
    String prepareForm(@SuppressWarnings("unused") @ModelAttribute("form") SignInForm form) {
        return "/signin";
    }
    
    @PostMapping
    String processForm(@ModelAttribute("form") @Validated SignInForm form, BindingResult result) {
        if (!result.hasErrors()) {
            var oneTimeToken = tokenService.generate(new GenerateOneTimeTokenRequest(form.getLogin()));
            
            System.out.println("OTT: " + oneTimeToken.getTokenValue());
            
            return "redirect:/";
        }
        
        return "/signin";
    }
}
