package org.protobeans.mybatis.config;

import java.sql.SQLException;

import javax.sql.DataSource;

import org.apache.ibatis.session.SqlSessionFactory;
import org.flywaydb.core.Flyway;
import org.mybatis.spring.SqlSessionFactoryBean;
import org.mybatis.spring.SqlSessionTemplate;
import org.protobeans.core.annotation.InjectFrom;
import org.protobeans.mybatis.annotation.EnableMyBatis;
import org.protobeans.postgresql.jdbc.PostgreSqlJdbc;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.DependsOn;
import org.springframework.jdbc.support.JdbcTransactionManager;
import org.springframework.transaction.annotation.EnableTransactionManagement;
import org.springframework.transaction.support.TransactionTemplate;

@Configuration(proxyBeanMethods = false)
@InjectFrom(EnableMyBatis.class)
@EnableTransactionManagement(proxyTargetClass = true)
public class MyBatisConfig {
    private String dbHost;
    private String dbPort;
    private String schema;
    private String user;
    private String password;
    private String maxPoolSize;
    private String transactionIsolation;
    private String typeHandlersPackage;
    private String migrationsPath;

    @Bean(destroyMethod = "close")
    public DataSource pgDataSource() throws SQLException {
        return PostgreSqlJdbc.createDataSource(dbHost, dbPort, schema, user, password,
                                               maxPoolSize, transactionIsolation);
    }

    @Bean(initMethod = "migrate")
    public Flyway pgFlyway(DataSource pgDataSource) {
        return PostgreSqlJdbc.flyway(pgDataSource, migrationsPath);
    }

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

    @Bean
    public JdbcTransactionManager pgTransactionManager(DataSource pgDataSource) {
        return new JdbcTransactionManager(pgDataSource);
    }

    @Bean
    public TransactionTemplate pgTransactionTemplate(JdbcTransactionManager pgTransactionManager) {
        return new TransactionTemplate(pgTransactionManager);
    }
}
