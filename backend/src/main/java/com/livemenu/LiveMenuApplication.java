package com.livemenu;

import com.livemenu.config.LiveMenuProperties;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.EnableConfigurationProperties;

@SpringBootApplication
@EnableConfigurationProperties(LiveMenuProperties.class)
public class LiveMenuApplication {
    public static void main(String[] args) {
        SpringApplication.run(LiveMenuApplication.class, args);
    }
}
