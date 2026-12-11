package org.protobeans.webapp.example.controller;

import org.protobeans.security.annotation.PermitAll;
import org.protobeans.webapp.example.model.SignInOttForm;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.RequestMapping;

@Controller
@RequestMapping(path = "/signin_ott")
@PermitAll("/signin_ott")
@PreAuthorize("hasAuthority('FACTOR_PASSWORD')")
public class SignInOttController {
    @GetMapping
    String prepareForm(@SuppressWarnings("unused") @ModelAttribute("form") SignInOttForm form) {
        return "/signin_ott";
    }
}
