/*
 * Copyright 2015-2026 the original author or authors.
 * Licensed under the Apache License, Version 2.0 (the "License").
 * You may obtain a copy of the License at https://www.apache.org/licenses/LICENSE-2.0.
 *
 * Adapted for ProtoBeans from FreeMarkerSqlSource and MyBatisParamDirective in
 * https://github.com/mybatis/freemarker-scripting/tree/6804ff710da55efc05ef9a32f98a572cdb70a294
 * Generated parameters are kept in BoundSql instead of modifying mapper arguments.
 */
package org.protobeans.mybatis.scripting;

import java.io.IOException;
import java.io.StringWriter;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.apache.ibatis.builder.ParameterMappingTokenHandler;
import org.apache.ibatis.builder.SqlSourceBuilder;
import org.apache.ibatis.mapping.BoundSql;
import org.apache.ibatis.mapping.ParameterMapping;
import org.apache.ibatis.mapping.SqlSource;
import org.apache.ibatis.parsing.GenericTokenParser;
import org.apache.ibatis.reflection.ParamNameResolver;
import org.apache.ibatis.scripting.ScriptingException;
import org.apache.ibatis.session.Configuration;

import freemarker.core.Environment;
import freemarker.template.Template;
import freemarker.template.TemplateDirectiveBody;
import freemarker.template.TemplateDirectiveModel;
import freemarker.template.TemplateException;
import freemarker.template.TemplateHashModel;
import freemarker.template.TemplateModel;
import freemarker.template.TemplateModelException;
import freemarker.template.TemplateScalarModel;
import freemarker.template.utility.DeepUnwrap;

record FreeMarkerSqlSource(Template template, Configuration configuration, Class<?> parameterType,
                           ParamNameResolver paramNameResolver) implements SqlSource {
    @Override
    public BoundSql getBoundSql(Object parameterObject) {
        Map<String, Object> additionalParameters = new HashMap<>();
        var sql = render(parameterObject, additionalParameters);

        List<ParameterMapping> parameterMappings = new ArrayList<>();
        var handler = new ParameterMappingTokenHandler(parameterMappings, configuration, parameterObject,
                                                       parameterType, additionalParameters, paramNameResolver, true);
        var parser = new GenericTokenParser("#{", "}", handler);
        var sqlSource = SqlSourceBuilder.buildSqlSource(configuration, parser.parse(sql), parameterMappings);
        var boundSql = sqlSource.getBoundSql(parameterObject);
        additionalParameters.forEach(boundSql::setAdditionalParameter);
        return boundSql;
    }

    private String render(Object parameterObject, Map<String, Object> additionalParameters) {
        try (var writer = new StringWriter()) {
            var model = template.getObjectWrapper().wrap(parameterObject);
            var root = model instanceof TemplateHashModel
                    ? model
                    : Collections.singletonMap("_parameter", parameterObject);
            var environment = template.createProcessingEnvironment(root, writer);
            environment.setGlobalVariable("p", new PreparedParameterDirective(additionalParameters));
            environment.process();
            return writer.toString();
        } catch (TemplateException | IOException e) {
            throw new ScriptingException("Could not render FreeMarker SQL template", e);
        }
    }

    /** Writes a MyBatis placeholder for a named parameter or a value computed by the template. */
    private record PreparedParameterDirective(Map<String, Object> parameters) implements TemplateDirectiveModel {
        @Override
        @SuppressWarnings("rawtypes")
        public void execute(Environment environment, Map arguments, TemplateModel[] loopVariables,
                            TemplateDirectiveBody body) throws TemplateException, IOException {
            String name;
            if (arguments.size() == 1 && arguments.containsKey("value")) {
                name = "__freemarker_parameter_" + parameters.size();
                var model = (TemplateModel) arguments.get("value");
                parameters.put(name, model == null ? null : DeepUnwrap.unwrap(model));
            } else if (arguments.size() == 1 && arguments.get("name") instanceof TemplateScalarModel named) {
                name = named.getAsString();
                if (name.isBlank() || name.contains("}")) {
                    throw new TemplateModelException("Invalid parameter name for <@p>");
                }
            } else {
                throw new TemplateModelException("<@p> requires either name or value");
            }
            environment.getOut().write("#{" + name + "}");
        }
    }
}
