
package com.qualitrack.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpHeaders;
import org.springframework.web.client.RestClient;

@Configuration
public class SonarQubeConfig {

    @Bean
    public RestClient sonarQubeRestClient(
            RestClient.Builder builder,
            @Value("${app.sonar.url}") String sonarUrl,
            @Value("${app.sonar.token}") String sonarToken) {

        return builder
                .baseUrl(sonarUrl)
                .defaultHeader(
                        HttpHeaders.AUTHORIZATION,
                        "Bearer " + sonarToken
                )
                .build();
    }
}
