package org.protobeans.webapp.example;

import org.protobeans.freemarker.annotation.EnableFreeMarker;
import org.protobeans.mvc.annotation.EnableMvc;
import org.protobeans.mvc.annotation.EnableSwagger3;
import org.protobeans.mybatis.annotation.EnableMyBatis;
import org.protobeans.security.annotation.EnableRestSecurity;
import org.protobeans.security.annotation.EnableSecurity;
import org.protobeans.session.annotation.EnablePostgreSqlSession;
import org.protobeans.session.annotation.EnableSpringSessionRememberMe;
import org.protobeans.undertow.MvcEntryPoint;
import org.protobeans.undertow.annotation.EnableUndertow;
import org.springframework.context.annotation.ComponentScan;
import org.springframework.context.annotation.PropertySource;

@EnableUndertow(port = "${webapp.port:28787}", errorPage = "/error")
@EnableFreeMarker(devMode = "true")
@EnableMvc
@EnableSecurity
@EnableRestSecurity
@EnablePostgreSqlSession
@EnableSpringSessionRememberMe
// @EnableMail(host = "smtp.sendgrid.net", user = "apikey", password = "${emailPassword}")
@EnableMyBatis(schema = "demo",
               dbHost = "127.0.0.1",
               dbPort = "${webapp.db.port:5432}",
               user = "postgres",
               password = "changeme",
               basePackages = "org.protobeans.webapp.example.repository",
               typeHandlersPackage = "org.protobeans.webapp.example.repository",
               migrationsPath = "migrations")
@ComponentScan(basePackages = "org.protobeans.webapp.example")
@EnableSwagger3
@PropertySource("classpath:application.properties")
public class Main {
    @SuppressWarnings("resource")
    public static void main(String[] args) {
        MvcEntryPoint.run(Main.class);
    }
}
