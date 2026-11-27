package com.agil.presences;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.autoconfigure.security.servlet.UserDetailsServiceAutoConfiguration;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;

// L'utilisateur en mémoire généré par Spring Boot est exclu : les comptes viendront de la base.
@SpringBootApplication(exclude = UserDetailsServiceAutoConfiguration.class)
@ConfigurationPropertiesScan
public class PresencesApplication {

    public static void main(String[] args) {
        SpringApplication.run(PresencesApplication.class, args);
    }
}
