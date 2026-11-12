package org.protobeans.security.config;

import org.springframework.security.config.annotation.web.builders.HttpSecurity;

@FunctionalInterface
public interface ProtobeansSecurityCustomizer {
    void customize(HttpSecurity http) throws Exception;
}