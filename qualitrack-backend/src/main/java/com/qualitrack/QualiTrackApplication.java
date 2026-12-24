
package com.qualitrack;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication
@EnableScheduling
public class QualiTrackApplication {

    public static void main(String[] args) {
        SpringApplication.run(QualiTrackApplication.class, args);
    }
}
