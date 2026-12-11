package org.protobeans.webapp.example.controller;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.authentication.RememberMeServices;
import org.springframework.security.web.authentication.logout.LogoutHandler;
import org.springframework.security.web.authentication.logout.SecurityContextLogoutHandler;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

@Controller
@RequestMapping(path = "/logout")
public class SignOutController {
    @Autowired HttpServletRequest servletRequest;
    
    @Autowired HttpServletResponse servletResponse;
    
    @Autowired RememberMeServices rememberMeServices;

    @GetMapping
    String logout() {
        var authentication = SecurityContextHolder.getContext().getAuthentication();
        if (rememberMeServices instanceof LogoutHandler handler) {
            handler.logout(servletRequest, servletResponse, authentication);
        }
        new SecurityContextLogoutHandler().logout(servletRequest, servletResponse, authentication);
        
        return "redirect:/signin";
    }
}

