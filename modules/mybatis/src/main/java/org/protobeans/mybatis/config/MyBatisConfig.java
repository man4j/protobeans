package org.protobeans.mybatis.config;

import javax.sql.DataSource;

import org.apache.ibatis.session.SqlSessionFactory;
import org.mybatis.spring.SqlSessionFactoryBean;
import org.mybatis.spring.SqlSessionTemplate;
import org.protobeans.core.annotation.InjectFrom;
import org.protobeans.mybatis.annotation.EnableMyBatis;
import org.protobeans.postgresql.config.PostgreSqlJdbcConfig;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.DependsOn;

@Configuration(proxyBeanMethods = false)
@InjectFrom(EnableMyBatis.class)
public class MyBatisConfig extends PostgreSqlJdbcConfig {
    private String typeHandlersPackage;

    @Bean
    @DependsOn("pgFlyway")
    public SqlSessionFactoryBean sqlSessionFactory(DataSource pgDataSource) {
        var configuration = new org.apache.ibatis.session.Configuration();
        configuration.setMapUnderscoreToCamelCase(true);

        var factory = new SqlSessionFactoryBean();
        factory.setDataSource(pgDataSource);
        factory.setConfiguration(configuration);
        factory.setTypeHandlersPackage(typeHandlersPackage);
        return factory;
    }

    @Bean
    public SqlSessionTemplate sqlSessionTemplate(SqlSessionFactory sqlSessionFactory) {
        return new SqlSessionTemplate(sqlSessionFactory);
    }
}
