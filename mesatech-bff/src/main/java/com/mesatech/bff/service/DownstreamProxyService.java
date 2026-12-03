package com.mesatech.bff.service;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.*;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientResponseException;

@Service
public class DownstreamProxyService {

    private final RestClient catalogoClient;
    private final RestClient solicitudesClient;

    public DownstreamProxyService(
            @Value("${app.services.catalogo-url}") String catalogoUrl,
            @Value("${app.services.solicitudes-url}") String solicitudesUrl
    ) {
        JdkClientHttpRequestFactory requestFactory = new JdkClientHttpRequestFactory();
        this.catalogoClient = RestClient.builder().requestFactory(requestFactory).baseUrl(catalogoUrl).build();
        this.solicitudesClient = RestClient.builder().requestFactory(requestFactory).baseUrl(solicitudesUrl).build();
    }

    public ResponseEntity<String> forwardToCatalogo(HttpMethod method, String path, String body) {
        return forward(catalogoClient, method, path, body, null);
    }

    public ResponseEntity<String> forwardToSolicitudes(HttpMethod method, String path, String body, String userId) {
        return forward(solicitudesClient, method, path, body, userId);
    }

    private ResponseEntity<String> forward(
            RestClient client,
            HttpMethod method,
            String path,
            String body,
            String userId
    ) {
        try {
            RestClient.RequestBodySpec spec = client.method(method).uri(path);
            if (userId != null && !userId.isBlank()) {
                spec.header("X-User-Id", userId);
            }
            if (body != null && !body.isBlank()
                    && (method == HttpMethod.POST || method == HttpMethod.PUT || method == HttpMethod.PATCH)) {
                spec.contentType(MediaType.APPLICATION_JSON).body(body);
            }

            ResponseEntity<String> upstream = spec.retrieve().toEntity(String.class);
            HttpHeaders headers = new HttpHeaders();
            if (upstream.getHeaders().getContentType() != null) {
                headers.setContentType(upstream.getHeaders().getContentType());
            } else {
                headers.setContentType(MediaType.APPLICATION_JSON);
            }
            return ResponseEntity.status(upstream.getStatusCode()).headers(headers).body(upstream.getBody());
        } catch (RestClientResponseException ex) {
            HttpHeaders headers = new HttpHeaders();
            headers.setContentType(MediaType.APPLICATION_JSON);
            return ResponseEntity.status(ex.getStatusCode()).headers(headers).body(ex.getResponseBodyAsString());
        }
    }
}
