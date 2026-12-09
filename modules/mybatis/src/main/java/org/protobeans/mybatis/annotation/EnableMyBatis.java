package org.protobeans.mybatis.annotation;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

import org.apache.ibatis.annotations.Mapper;
import org.mybatis.spring.annotation.MapperScan;
import org.protobeans.mybatis.config.MyBatisConfig;
import org.springframework.context.annotation.Import;
import org.springframework.core.annotation.AliasFor;

@Retention(RetentionPolicy.RUNTIME)
@Target(ElementType.TYPE)
@Import(MyBatisConfig.class)
@MapperScan(annotationClass = Mapper.class, sqlSessionTemplateRef = "sqlSessionTemplate")
public @interface EnableMyBatis {
    String dbHost();

    String dbPort() default "5432";

    /** PostgreSQL database name, as in {@code EnablePostgreSql}. */
    String schema();

    String user();

    String password();

    String maxPoolSize() default "auto";

    String transactionIsolation() default "TRANSACTION_READ_COMMITTED";

    /** Packages that contain mappers. Defaults to the annotated class's package. */
    @AliasFor(annotation = MapperScan.class, attribute = "basePackages")
    String[] basePackages() default {};

    /** Comma-separated packages to scan for MyBatis type handlers. */
    String typeHandlersPackage() default "";

    String migrationsPath() default "migrations/postgres";
}
