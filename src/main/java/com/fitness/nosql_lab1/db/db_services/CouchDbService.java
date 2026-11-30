package com.fitness.nosql_lab1.db.db_services;

import com.fitness.nosql_lab1.db.db_services.data.CouchResponse;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClient;
import tools.jackson.databind.JavaType;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.util.List;
import java.util.Optional;

@Slf4j
@Service
public class CouchDbService {

    private final RestClient node1Client;
    private final RestClient node2Client;
    private final ObjectMapper objectMapper;

    public CouchDbService(
            @Qualifier("couchNode1Client") RestClient node1Client,
            @Qualifier("couchNode2Client") RestClient node2Client,
            ObjectMapper objectMapper
    ) {
        this.node1Client = node1Client;
        this.node2Client = node2Client;
        this.objectMapper = objectMapper;
    }

    public RestClient getClient(int node) {
        return (node == 2) ? node2Client : node1Client;
    }

    public <T> CouchResponse.DocActionResult save(String id, T document, int node) {
        return getClient(node)
                .put()
                .uri("/{id}", id)
                .contentType(MediaType.APPLICATION_JSON)
                .body(document)
                .retrieve()
                .body(CouchResponse.DocActionResult.class);
    }

    public <T> Optional<T> findById(String id, Class<T> clazz, boolean includeConflicts, int node) {
        try {
            T doc = getClient(node)
                    .get()
                    .uri(uriBuilder -> uriBuilder
                            .path("/{id}")
                            .queryParam("conflicts", includeConflicts)
                            .build(id))
                    .retrieve()
                    .body(clazz);
            return Optional.ofNullable(doc);
        } catch (HttpClientErrorException e) {
            if (e.getStatusCode() == HttpStatus.NOT_FOUND) {
                return Optional.empty();
            }
            throw e;
        }
    }

    public <T> Optional<T> findByIdAndRev(String id, String rev, Class<T> clazz, int node) {
        try {
            T doc = getClient(node)
                    .get()
                    .uri(uriBuilder -> uriBuilder
                            .path("/{id}")
                            .queryParam("rev", rev)
                            .build(id))
                    .retrieve()
                    .body(clazz);
            return Optional.ofNullable(doc);
        } catch (HttpClientErrorException e) {
            if (e.getStatusCode() == HttpStatus.NOT_FOUND) {
                return Optional.empty();
            }
            throw e;
        }
    }

    public CouchResponse.DocActionResult delete(String id, String rev, int node) {
        return getClient(node)
                .delete()
                .uri(uriBuilder -> uriBuilder
                        .path("/{id}")
                        .queryParam("rev", rev)
                        .build(id))
                .retrieve()
                .body(CouchResponse.DocActionResult.class);
    }

    public <T> List<T> find(Object mangoQuery, Class<T> clazz, int node) {
        try {
            String rawJson = getClient(node)
                    .post()
                    .uri("/_find")
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(mangoQuery)
                    .retrieve()
                    .body(String.class);

            JavaType type = objectMapper.getTypeFactory()
                    .constructParametricType(CouchResponse.MangoFindResult.class, clazz);
            CouchResponse.MangoFindResult<T> result = objectMapper.readValue(rawJson, type);

            if (result.getWarning() != null) {
                log.warn("CouchDB Mango warning: {}", result.getWarning());
            }
            return result.getDocs();
        } catch (Exception e) {
            throw new RuntimeException("ошибка при выполнении Mango-запроса в CouchDB", e);
        }
    }

    public void createIndex(Object indexDefinition, int node) {
        getClient(node)
                .post()
                .uri("/_index")
                .contentType(MediaType.APPLICATION_JSON)
                .body(indexDefinition)
                .retrieve()
                .toBodilessEntity();
    }

    public JsonNode queryView(String designDoc, String viewName, boolean reduce, int node) {
        return getClient(node)
                .get()
                .uri(uriBuilder -> uriBuilder
                        .path("/_design/{ddoc}/_view/{view}")
                        .queryParam("reduce", reduce)
                        .build(designDoc, viewName))
                .retrieve()
                .body(JsonNode.class);
    }

    public CouchResponse.DocActionResult putAttachment(
            String docId, String rev, String filename, byte[] data, String contentType, int node
    ) {
        return getClient(node)
                .put()
                .uri(uriBuilder -> uriBuilder
                        .path("/{id}/{filename}")
                        .queryParam("rev", rev)
                        .build(docId, filename))
                .contentType(MediaType.parseMediaType(contentType))
                .body(data)
                .retrieve()
                .body(CouchResponse.DocActionResult.class);
    }

    public ResponseEntity<byte[]> getAttachment(String docId, String filename, int node) {
        return getClient(node)
                .get()
                .uri("/{id}/{filename}", docId, filename)
                .retrieve()
                .toEntity(byte[].class);
    }

    public CouchResponse.DocActionResult deleteAttachment(String docId, String rev, String filename, int node) {
        return getClient(node)
                .delete()
                .uri(uriBuilder -> uriBuilder
                        .path("/{id}/{filename}")
                        .queryParam("rev", rev)
                        .build(docId, filename))
                .retrieve()
                .body(CouchResponse.DocActionResult.class);
    }

}
