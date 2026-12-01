package com.clothic.backend.notification;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.doThrow;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import com.clothic.backend.auth.TestTokens;
import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.crypto.MACSigner;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = {
        "clothic.auth.issuer=" + TestTokens.ISSUER,
        "clothic.auth.hmac-secret=" + NotificationDeleteApiTest.SECRET,
})
class NotificationDeleteFailureTest {
    @LocalServerPort private int port;
    @MockitoBean private NotificationService service;

    @Test
    void databaseFailureDoesNotExposeSqlOrCredentials() throws Exception {
        doThrow(new DataAccessResourceFailureException("delete from notifications password=private-role-password"))
                .when(service).delete(any(UUID.class), any(UUID.class));
        String token = TestTokens.sign(new MACSigner(NotificationDeleteApiTest.SECRET), JWSAlgorithm.HS256,
                null, TestTokens.supabaseClaims().build());
        for (String path : List.of("/api/notifications/9a111111-1111-4111-8111-111111111111")) {
            try (HttpClient client = HttpClient.newHttpClient()) {
                HttpRequest request = HttpRequest.newBuilder(URI.create("http://localhost:" + port + path))
                        .header("Authorization", "Bearer " + token).DELETE().build();
                HttpResponse<String> response = client.send(request, HttpResponse.BodyHandlers.ofString());
                assertEquals(500, response.statusCode());
                assertFalse(response.body().contains("delete from"));
                assertFalse(response.body().contains("private-role-password"));
            }
        }
    }
}
