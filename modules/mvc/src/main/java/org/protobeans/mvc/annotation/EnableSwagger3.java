package org.protobeans.mvc.annotation;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

import org.springdoc.core.configuration.SpringDocConfiguration;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.context.annotation.ImportCandidates;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.DeferredImportSelector;
import org.springframework.context.annotation.Import;
import org.springframework.core.type.AnnotationMetadata;

@Retention(RetentionPolicy.RUNTIME)
@Target(ElementType.TYPE)
@EnableConfigurationProperties
// Остальные конфигурации springdoc проверяют наличие SpringDocConfiguration через @ConditionalOnBean.
@Import({SpringDocConfiguration.class, EnableSwagger3.SpringDocImports.class})
public @interface EnableSwagger3 {

    class SpringDocImports implements DeferredImportSelector {
        @Override
        public String[] selectImports(AnnotationMetadata metadata) {
            return ImportCandidates.load(AutoConfiguration.class, getClass().getClassLoader())
                    .getCandidates().stream()
                    .filter(name -> name.startsWith("org.springdoc.core.") || name.startsWith("org.springdoc.webmvc."))
                    .filter(name -> !name.equals(SpringDocConfiguration.class.getName()))
                    .distinct()
                    .toArray(String[]::new);
        }
    }
}
