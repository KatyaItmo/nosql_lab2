package com.fitness.nosql_lab1.configs;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpHeaders;
import org.springframework.web.client.RestClient;

import java.nio.charset.StandardCharsets;
import java.util.Base64;

@Configuration
public class CouchDbConfig {

    @Value("${couchdb.node1.url}")
    private String node1Url;

    @Value("${couchdb.node2.url}")
    private String node2Url;

    @Value("${couchdb.username}")
    private String username;

    @Value("${couchdb.password}")
    private String password;

    @Value("${couchdb.database}")
    private String database;

    @Bean(name = "couchNode1Client")
    public RestClient couchNode1Client() {
        return buildClient(node1Url);
    }

    @Bean(name = "couchNode2Client")
    public RestClient couchNode2Client() {
        return buildClient(node2Url);
    }

    private RestClient buildClient(String baseUrl) {
        String auth = username + ":" + password;
        String encodedAuth = Base64.getEncoder().encodeToString(auth.getBytes(StandardCharsets.UTF_8));

        String fullDbUrl = baseUrl + "/" + database;

        return RestClient.builder()
                .baseUrl(fullDbUrl)
                .defaultHeader(HttpHeaders.AUTHORIZATION, "Basic " + encodedAuth)
                .build();
    }
}
