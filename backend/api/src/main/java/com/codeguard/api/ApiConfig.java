package com.codeguard.api;

import com.codeguard.worker.WorkerLauncher;
import java.io.File;
import java.net.InetAddress;
import org.springframework.boot.system.ApplicationHome;
import org.springframework.boot.web.server.ConfigurableWebServerFactory;
import org.springframework.boot.web.server.WebServerFactoryCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.CorsRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

@Configuration
class ApiConfig implements WebMvcConfigurer {

    /** The Vite dev server only; any other browser origin gets 403. */
    @Override
    public void addCorsMappings(CorsRegistry registry) {
        registry.addMapping("/api/**").allowedOrigins("http://localhost:5173", "http://127.0.0.1:5173")
                .allowedMethods("GET", "POST").allowedHeaders("Content-Type");
    }

    /** Local only (D-049). Runs after Spring's own customizer, so server.address cannot widen it. */
    @Bean
    WebServerFactoryCustomizer<ConfigurableWebServerFactory> loopbackOnly() {
        return factory -> factory.setAddress(InetAddress.getLoopbackAddress());
    }

    @Bean
    Worker worker() {
        return WorkerLauncher.forWorkerMain(workerClassPath())::run;
    }

    /** Packaged: the plain jars in worker/lib next to the API jar. From classes (tests, IDE, spring-boot:run): our own class path. */
    private static String workerClassPath() {
        File jar = new ApplicationHome(CodeGuardApplication.class).getSource();
        if (jar == null || !jar.isFile()) return System.getProperty("java.class.path");
        File lib = new File(jar.getAbsoluteFile().getParentFile(), "worker/lib");
        if (!lib.isDirectory()) throw new IllegalStateException("Missing worker libraries next to the API jar: " + lib);
        return lib + File.separator + "*";
    }
}
