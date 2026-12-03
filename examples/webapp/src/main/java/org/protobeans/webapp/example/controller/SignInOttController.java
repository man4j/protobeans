package org.protobeans.webapp.example.controller;

import org.protobeans.security.annotation.PermitAll;
import org.protobeans.webapp.example.model.SignInOttForm;
import org.springframework.stereotype.Controller;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.RequestMapping;

import jakarta.servlet.http.HttpServletRequest;

@Controller
@RequestMapping(path = "/signin_ott")
@PermitAll("/signin_ott")
public class SignInOttController {
    @GetMapping
    String prepareForm(@SuppressWarnings("unused") @ModelAttribute("form") SignInOttForm form,
            BindingResult result,
            HttpServletRequest request) {
        // POST обрабатывает OneTimeTokenAuthenticationFilter. Контроллер только переносит признак
        // неуспешной аутентификации из failure URL в обычный блок ошибок формы.
        if (request.getParameterMap().containsKey("error")) {
            result.rejectValue("token", "SignInOttAuthentication.incorrectToken");
        }

        return "/signin_ott";
    }
}
