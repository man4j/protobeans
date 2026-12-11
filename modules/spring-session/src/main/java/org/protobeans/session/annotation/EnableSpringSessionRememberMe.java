package org.protobeans.session.annotation;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

import org.protobeans.session.config.SpringSessionRememberMeConfig;
import org.springframework.context.annotation.Import;

@Documented
@Retention(RetentionPolicy.RUNTIME)
@Target(ElementType.TYPE)
@Import(SpringSessionRememberMeConfig.class)
public @interface EnableSpringSessionRememberMe {
    String parameterName() default "remember-me";

    /** Maximum inactivity in seconds for a remembered session. Defaults to 30 days. */
    int validitySeconds() default 30 * 24 * 60 * 60;
}
