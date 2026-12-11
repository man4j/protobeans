package org.protobeans.session.config;

import java.util.Collection;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.convert.support.GenericConversionService;
import org.springframework.security.authentication.ott.OneTimeTokenAuthentication;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.jackson.SecurityJacksonModules;
import org.springframework.session.config.SessionRepositoryCustomizer;
import org.springframework.session.jdbc.JdbcIndexedSessionRepository;
import org.springframework.web.WebApplicationInitializer;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;

import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.jsontype.BasicPolymorphicTypeValidator;

@Configuration(proxyBeanMethods = false)
public class PostgreSqlSessionConfig {
    @Bean
    public GenericConversionService springSessionConversionService() {
        var typeValidator = BasicPolymorphicTypeValidator.builder()
                                                         .allowIfSubType(Object.class);

        var classLoader = PostgreSqlSessionConfig.class.getClassLoader();

        var mapper = JsonMapper.builder()
                               .addModules(SecurityJacksonModules.getModules(classLoader, typeValidator))
                               .addMixIn(Authentication.class, AuthenticationMixin.class)
                               .addMixIn(UserDetails.class, UserDetailsMixin.class)
                               .addMixIn(OneTimeTokenAuthentication.class, OneTimeTokenAuthenticationMixin.class)
                               .build();

        var writer = mapper.writerFor(Object.class);

        var conversionService = new GenericConversionService();
        conversionService.addConverter(Object.class, byte[].class, writer::writeValueAsBytes);
        conversionService.addConverter(byte[].class, Object.class, bytes -> mapper.readValue(bytes, Object.class));

        return conversionService;
    }

    @Bean
    public SessionRepositoryCustomizer<JdbcIndexedSessionRepository> postgreSqlSessionQueries() {
        return repository -> {
            repository.setCreateSessionAttributeQuery("""
                    INSERT INTO %TABLE_NAME%_ATTRIBUTES (SESSION_PRIMARY_ID, ATTRIBUTE_NAME, ATTRIBUTE_BYTES)
                    VALUES (?, ?, convert_from(?, 'UTF8')::jsonb)
                    ON CONFLICT (SESSION_PRIMARY_ID, ATTRIBUTE_NAME)
                    DO UPDATE SET ATTRIBUTE_BYTES = EXCLUDED.ATTRIBUTE_BYTES
                    """);
            repository.setUpdateSessionAttributeQuery("""
                    UPDATE %TABLE_NAME%_ATTRIBUTES
                    SET ATTRIBUTE_BYTES = convert_from(?, 'UTF8')::jsonb
                    WHERE SESSION_PRIMARY_ID = ? AND ATTRIBUTE_NAME = ?
                    """);
        };
    }

    @Bean
    public Class<? extends WebApplicationInitializer> postgreSqlSessionInitializer() {
        return PostgreSqlSessionInitializer.class;
    }

    @JsonIgnoreProperties("credentials")
    private interface AuthenticationMixin {
        // empty
    }

    @JsonIgnoreProperties("password")
    private interface UserDetailsMixin {
        // empty
    }

    @JsonIgnoreProperties({"authenticated", "name", "credentials"})
    private abstract static class OneTimeTokenAuthenticationMixin {
        @SuppressWarnings("unused")
        @JsonCreator
        OneTimeTokenAuthenticationMixin(@JsonProperty("principal") Object principal,
                                        @JsonProperty("authorities") Collection<? extends GrantedAuthority> authorities) {
            // empty
        }
    }
}
