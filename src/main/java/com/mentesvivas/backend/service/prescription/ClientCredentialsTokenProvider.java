package com.mentesvivas.backend.service.prescription;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.mentesvivas.backend.config.SncrProperties;
import com.mentesvivas.backend.exception.common.ServiceUnavailableException;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;

@Component
@ConditionalOnProperty(name = "app.sncr.mode", havingValue = "ANVISA")
public class ClientCredentialsTokenProvider implements SncrTokenProvider {

    private static final Duration SAFETY_MARGIN = Duration.ofSeconds(30);

    @JsonIgnoreProperties(ignoreUnknown = true)
    record TokenPayload(
            @JsonProperty("access_token") String accessToken,
            @JsonProperty("expires_in") Long expiresIn
    ) {
    }

    private final RestClient authClient;
    private final SncrProperties properties;
    private final Clock clock;
    private String cachedToken;
    private Instant cachedUntil = Instant.MIN;

    public ClientCredentialsTokenProvider(@Qualifier("sncrAuthRestClient") RestClient authClient,
                                          SncrProperties properties, Clock clock) {
        this.authClient = authClient;
        this.properties = properties;
        this.clock = clock;
    }

    @Override
    public synchronized String token() {
        Instant now = clock.instant();
        if (cachedToken != null && now.isBefore(cachedUntil)) {
            return cachedToken;
        }
        TokenPayload payload = request();
        if (payload == null || payload.accessToken() == null || payload.accessToken().isBlank()) {
            throw new ServiceUnavailableException("O SNCR nao devolveu um token de acesso. Tente novamente.", null);
        }
        long lifetime = payload.expiresIn() == null ? 0 : payload.expiresIn();
        cachedToken = payload.accessToken();
        cachedUntil = now.plusSeconds(lifetime).minus(SAFETY_MARGIN);
        return cachedToken;
    }

    private TokenPayload request() {
        MultiValueMap<String, String> form = new LinkedMultiValueMap<>();
        form.add("grant_type", "client_credentials");
        form.add("client_id", properties.clientId());
        form.add("client_secret", properties.clientSecret());
        try {
            return authClient.post().uri(properties.tokenUrl()).contentType(MediaType.APPLICATION_FORM_URLENCODED)
                    .body(form).retrieve().body(TokenPayload.class);
        } catch (RestClientException ex) {
            throw new ServiceUnavailableException("Nao foi possivel autenticar no SNCR agora. Tente novamente.", ex);
        }
    }
}
