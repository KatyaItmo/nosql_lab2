package com.fitness.nosql_lab1.configs;

import io.etcd.jetcd.Client;
import io.etcd.jetcd.KV;
import io.etcd.jetcd.Lease;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class EtcdConfig {

    @Value("${etcd.endpoints}")
    private String etcdEndpoints;

    @Bean(destroyMethod = "close")
    public Client etcdClient() {
        String[] endpoints = etcdEndpoints.split(",");
        return Client.builder()
                .endpoints(endpoints)
                .build();
    }

    @Bean
    public KV kvClient(Client client) {
        return client.getKVClient();
    }

    @Bean
    public Lease leaseClient(Client client) {
        return client.getLeaseClient();
    }
}
