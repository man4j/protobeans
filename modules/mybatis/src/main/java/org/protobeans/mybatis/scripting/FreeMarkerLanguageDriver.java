package org.protobeans.mybatis.scripting;

import java.io.IOException;

import org.apache.ibatis.builder.BuilderException;
import org.apache.ibatis.mapping.SqlSource;
import org.apache.ibatis.reflection.ParamNameResolver;
import org.apache.ibatis.scripting.xmltags.XMLLanguageDriver;
import org.apache.ibatis.session.Configuration;

import freemarker.template.Template;
import freemarker.template.TemplateExceptionHandler;

/** Renders inline FreeMarker SQL before MyBatis binds the JDBC parameters. */
public class FreeMarkerLanguageDriver extends XMLLanguageDriver {
    private static final freemarker.template.Configuration FREEMARKER = createConfiguration();

    @Override
    public SqlSource createSqlSource(Configuration configuration, String script, Class<?> parameterType) {
        return createSqlSource(configuration, script, parameterType, null);
    }

    @Override
    public SqlSource createSqlSource(Configuration configuration, String script, Class<?> parameterType,
                                     ParamNameResolver paramNameResolver) {
        Template template;
        try {
            template = new Template("MyBatis SQL", script, FREEMARKER);
        } catch (IOException e) {
            throw new BuilderException("Could not parse FreeMarker SQL template", e);
        }

        return new FreeMarkerSqlSource(template, configuration, parameterType, paramNameResolver);
    }

    private static freemarker.template.Configuration createConfiguration() {
        var configuration = new freemarker.template.Configuration(freemarker.template.Configuration.VERSION_2_3_34);
        // Keep MyBatis #{...} placeholders intact while FreeMarker renders the SQL.
        configuration.setInterpolationSyntax(freemarker.template.Configuration.DOLLAR_INTERPOLATION_SYNTAX);
        configuration.setNumberFormat("computer");
        configuration.setTemplateExceptionHandler(TemplateExceptionHandler.RETHROW_HANDLER);
        configuration.setLogTemplateExceptions(false);
        return configuration;
    }
}
