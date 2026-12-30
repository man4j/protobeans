package org.protobeans.postgresql.config;

import java.sql.SQLException;

import javax.sql.DataSource;

import org.flywaydb.core.Flyway;
import org.protobeans.postgresql.jdbc.PostgreSqlJdbc;
import org.springframework.context.annotation.Bean;
import org.springframework.jdbc.support.JdbcTransactionManager;
import org.springframework.transaction.annotation.EnableTransactionManagement;
import org.springframework.transaction.support.TransactionTemplate;

/** The concrete configuration supplies the database settings through @InjectFrom. */
@EnableTransactionManagement(proxyTargetClass = true)
public abstract class PostgreSqlJdbcConfig {
    private String dbHost;
    private String dbPort;
    private String schema;
    private String user;
    private String password;
    private String maxPoolSize;
    private String transactionIsolation;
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
    public JdbcTransactionManager pgTransactionManager(DataSource pgDataSource) {
        return new JdbcTransactionManager(pgDataSource);
    }

    @Bean
    public TransactionTemplate pgTransactionTemplate(JdbcTransactionManager pgTransactionManager) {
        return new TransactionTemplate(pgTransactionManager);
    }
}
