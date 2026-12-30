package org.protobeans.undertow.example;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.net.BindException;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.util.Map;
import java.util.concurrent.ExecutorService;

import org.junit.jupiter.api.Test;
import org.protobeans.undertow.annotation.EnableUndertow;
import org.springframework.beans.factory.BeanCreationException;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;
import org.springframework.core.env.MapPropertySource;

import io.undertow.servlet.Servlets;
import io.undertow.servlet.api.DeploymentManager;

class UndertowLifecycleTest {
    @EnableUndertow(host = "127.0.0.1", port = "${test.port}")
    static class Application {
    }

    @Test
    void closingContextReleasesServerAndAllowsRestart() throws Exception {
        int port;
        try (var socket = new ServerSocket(0, 1, InetAddress.getByName("127.0.0.1"))) {
            port = socket.getLocalPort();
        }

        for (int i = 0; i < 2; i++) {
            DeploymentManager manager;
            ExecutorService executor;
            try (var context = application(port)) {
                context.refresh();
                manager = Servlets.defaultContainer().getDeployment("app.war");
                assertEquals(DeploymentManager.State.STARTED, manager.getState());
                executor = (ExecutorService) manager.getDeployment().getDeploymentInfo().getExecutor();
            }
            assertEquals(DeploymentManager.State.UNDEPLOYED, manager.getState());
            assertNull(Servlets.defaultContainer().getDeployment("app.war"));
            assertTrue(executor.isTerminated());
        }
    }

    @Test
    void occupiedPortDoesNotLeaveDeploymentBehind() throws Exception {
        try (var socket = new ServerSocket(0, 1, InetAddress.getByName("127.0.0.1"));
             var context = application(socket.getLocalPort())) {
            var failure = assertThrows(BeanCreationException.class, context::refresh);
            assertInstanceOf(BindException.class, failure.getMostSpecificCause());
            assertNull(Servlets.defaultContainer().getDeployment("app.war"));
        }
    }

    private AnnotationConfigApplicationContext application(int port) {
        var context = new AnnotationConfigApplicationContext();
        context.getEnvironment().getPropertySources().addFirst(new MapPropertySource("test", Map.of("test.port", port)));
        context.register(Application.class);
        return context;
    }
}
