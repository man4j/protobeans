package org.protobeans.session.annotation;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

import org.protobeans.session.config.PostgreSqlSessionConfig;
import org.springframework.context.annotation.Import;
import org.springframework.core.annotation.AliasFor;
import org.springframework.session.MapSession;
import org.springframework.session.jdbc.JdbcIndexedSessionRepository;
import org.springframework.session.jdbc.config.annotation.web.http.EnableJdbcHttpSession;

@Documented
@Retention(RetentionPolicy.RUNTIME)
@Target(ElementType.TYPE)
@EnableJdbcHttpSession
@Import(PostgreSqlSessionConfig.class)
public @interface EnablePostgreSqlSession {
    @AliasFor(annotation = EnableJdbcHttpSession.class)
    int maxInactiveIntervalInSeconds() default MapSession.DEFAULT_MAX_INACTIVE_INTERVAL_SECONDS;

    @AliasFor(annotation = EnableJdbcHttpSession.class)
    String cleanupCron() default JdbcIndexedSessionRepository.DEFAULT_CLEANUP_CRON;
}
