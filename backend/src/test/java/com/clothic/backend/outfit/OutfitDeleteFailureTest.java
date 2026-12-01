package com.clothic.backend.outfit;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.doThrow;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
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
        "clothic.auth.hmac-secret=" + OutfitDeleteApiTest.SECRET,
})
class OutfitDeleteFailureTest {
    @LocalServerPort private int port;
    @MockitoBean private OutfitDeleteService service;

    @Test
    void databaseFailureDoesNotExposeSqlOrCredentials() throws Exception {
        doThrow(new DataAccessResourceFailureException("delete from outfits password=private-role-password"))
                .when(service).delete(any(UUID.class), any(UUID.class));
        String token = TestTokens.sign(new MACSigner(OutfitDeleteApiTest.SECRET), JWSAlgorithm.HS256,
                null, TestTokens.supabaseClaims().build());
        try (HttpClient client = HttpClient.newHttpClient()) {
            HttpRequest request = HttpRequest.newBuilder(URI.create("http://localhost:" + port + "/api/outfits/da111111-1111-4111-8111-111111111111"))
                    .header("Authorization", "Bearer " + token).DELETE().build();
            HttpResponse<String> response = client.send(request, HttpResponse.BodyHandlers.ofString());
            assertEquals(500, response.statusCode());
            assertFalse(response.body().contains("delete from"));
            assertFalse(response.body().contains("private-role-password"));
        }
    }
}
