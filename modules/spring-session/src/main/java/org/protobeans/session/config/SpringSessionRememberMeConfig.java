package org.protobeans.session.config;

import org.protobeans.core.annotation.InjectFrom;
import org.protobeans.session.annotation.EnableSpringSessionRememberMe;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.session.security.web.authentication.SpringSessionRememberMeServices;

@Configuration(proxyBeanMethods = false)
@InjectFrom(EnableSpringSessionRememberMe.class)
public class SpringSessionRememberMeConfig {
    private String parameterName;

    private int validitySeconds;

    @Bean
    public SpringSessionRememberMeServices springSessionRememberMeServices() {
        var services = new SpringSessionRememberMeServices();
        services.setRememberMeParameterName(parameterName);
        services.setValiditySeconds(validitySeconds);
        return services;
    }
}
