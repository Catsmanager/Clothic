package com.clothic.backend.auth;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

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


@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = {
        "clothic.auth.local.signing-secret=" + AccountDeletionFailureTest.SECRET,
})
class AccountDeletionFailureTest {
    static final String SECRET = "account-failure-test-only-signing-secret-with-at-least-32-bytes-0";
    @LocalServerPort private int port;
    @MockitoBean private AccountStore accounts;
    @org.springframework.beans.factory.annotation.Autowired private AccessTokenIssuer issuer;

    @Test
    void databaseFailureDoesNotExposeSqlOrCredentials() throws Exception {
        when(accounts.delete(any(UUID.class)))
                .thenThrow(new DataAccessResourceFailureException("delete from users password=private-role-password"));
        String token = issuer.issue(UUID.randomUUID());
        try (HttpClient client = HttpClient.newHttpClient()) {
            HttpRequest request = HttpRequest.newBuilder(URI.create("http://localhost:" + port + "/api/account"))
                    .header("Authorization", "Bearer " + token).DELETE().build();
            HttpResponse<String> response = client.send(request, HttpResponse.BodyHandlers.ofString());
            assertEquals(500, response.statusCode());
            assertFalse(response.body().contains("delete from"));
            assertFalse(response.body().contains("private-role-password"));
        }
    }
}
