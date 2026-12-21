package com.tattle;

import com.tattle.config.TattleProperties;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.scheduling.annotation.EnableScheduling;

@EnableScheduling
@EnableConfigurationProperties(TattleProperties.class)
@SpringBootApplication
public class TattleApplication {

    public static void main(String[] args) {
        SpringApplication.run(TattleApplication.class, args);
    }
}
