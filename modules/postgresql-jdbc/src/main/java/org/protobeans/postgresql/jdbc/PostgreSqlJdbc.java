package org.protobeans.postgresql.jdbc;

import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.util.Properties;

import javax.sql.DataSource;

import org.flywaydb.core.Flyway;
import org.postgresql.ds.PGSimpleDataSource;

import com.zaxxer.hikari.HikariDataSource;

import lombok.extern.slf4j.Slf4j;

@Slf4j
public final class PostgreSqlJdbc {
    private PostgreSqlJdbc() {
    }

    public static HikariDataSource createDataSource(String dbHost, String dbPort, String schema,
                                                    String user, String password, String maxPoolSize,
                                                    String transactionIsolation) throws SQLException {
        var url = String.format("jdbc:postgresql://%s:%s/postgres", dbHost, dbPort);
        log.info("Check database exists: {}", url);

        var props = new Properties();
        props.put("user", user);
        props.put("password", password);
        props.put("ssl", false);

        try (var conn = new org.postgresql.Driver().connect(url, props);
             PreparedStatement ps = conn.prepareStatement("SELECT FROM pg_database WHERE datname = ?");) {
            ps.setString(1, schema);

            try (var rs = ps.executeQuery()) {
                if (!rs.next()) {
                    log.info("Create database: {}", schema);

                    try (PreparedStatement ps1 = conn.prepareStatement(String.format("CREATE DATABASE %s", schema))) {
                        ps1.execute();
                    }

                    try (PreparedStatement ps1 = conn.prepareStatement(String.format("GRANT ALL PRIVILEGES ON DATABASE %s TO %s", schema, user))) {
                        ps1.execute();
                    }
                } else {
                    log.info("Database {} already exists", schema);
                }
            }
        }

        var pgSimpleDataSource = new PGSimpleDataSource();
        pgSimpleDataSource.setUser(user);
        pgSimpleDataSource.setPassword(password);
        pgSimpleDataSource.setServerNames(new String[] {dbHost});
        pgSimpleDataSource.setPortNumbers(new int[] {Integer.parseInt(dbPort)});
        pgSimpleDataSource.setDatabaseName(schema);
        pgSimpleDataSource.setLoadBalanceHosts(true);
        pgSimpleDataSource.setSsl(false);
        pgSimpleDataSource.setReWriteBatchedInserts(true);

        log.info("[PROTOBEANS]: Use postgres URL: " + pgSimpleDataSource.getUrl());

        var ds = new HikariDataSource();
        ds.setDataSource(pgSimpleDataSource);
        ds.setMaximumPoolSize(maxPoolSize.equals("auto") ? Runtime.getRuntime().availableProcessors() * 4 : Integer.parseInt(maxPoolSize));
        ds.setAutoCommit(false);
        ds.setTransactionIsolation(transactionIsolation);
        ds.setKeepaliveTime(60_000);

        return ds;
    }

    public static Flyway flyway(DataSource dataSource, String migrationsPath) {
        return Flyway.configure()
                     .ignoreMigrationPatterns("*:missing")
                     .validateOnMigrate(false)
                     .locations("classpath:" + migrationsPath)
                     .dataSource(dataSource)
                     .baselineOnMigrate(true)
                     .load();
    }
}
