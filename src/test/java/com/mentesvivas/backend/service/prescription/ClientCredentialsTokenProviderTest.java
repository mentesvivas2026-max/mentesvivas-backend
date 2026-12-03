package com.mentesvivas.backend.service.prescription;

import com.mentesvivas.backend.config.SncrProperties;
import com.mentesvivas.backend.exception.common.ServiceUnavailableException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.client.ExpectedCount.once;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.content;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

class ClientCredentialsTokenProviderTest {

    private static final String TOKEN_URL = "https://auth.test/token";

    private static final class MutableClock extends Clock {
        private Instant now = Instant.parse("2026-12-02T12:00:00Z");

        void advance(Duration duration) {
            now = now.plus(duration);
        }

        @Override
        public java.time.ZoneId getZone() {
            return ZoneOffset.UTC;
        }

        @Override
        public Clock withZone(java.time.ZoneId zone) {
            return this;
        }

        @Override
        public Instant instant() {
            return now;
        }
    }

    private MockRestServiceServer server;
    private MutableClock clock;
    private ClientCredentialsTokenProvider provider;

    @BeforeEach
    void setUp() {
        RestClient.Builder builder = RestClient.builder();
        server = MockRestServiceServer.bindTo(builder).build();
        clock = new MutableClock();
        SncrProperties properties = new SncrProperties(SncrProperties.Mode.ANVISA, "https://sncr.test", TOKEN_URL,
                "mentesvivas", "segredo", "NRB", 50, Duration.ofSeconds(5));
        provider = new ClientCredentialsTokenProvider(builder.build(), properties, clock);
    }

    private void expectToken(String token, int expiresIn) {
        server.expect(once(), requestTo(TOKEN_URL)).andExpect(method(HttpMethod.POST))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("grant_type=client_credentials")))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("client_id=mentesvivas")))
                .andRespond(withSuccess("{\"access_token\":\"" + token + "\",\"expires_in\":" + expiresIn
                        + ",\"token_type\":\"Bearer\"}", MediaType.APPLICATION_JSON));
    }

    @Test
    void reusesTheTokenWhileItIsValid() {
        expectToken("abc", 300);

        assertThat(provider.token()).isEqualTo("abc");
        clock.advance(Duration.ofSeconds(200));
        assertThat(provider.token()).isEqualTo("abc");
        server.verify();
    }

    @Test
    void asksForANewTokenAfterTheSafetyMargin() {
        expectToken("abc", 300);
        expectToken("def", 300);

        assertThat(provider.token()).isEqualTo("abc");
        clock.advance(Duration.ofSeconds(280));
        assertThat(provider.token()).isEqualTo("def");
        server.verify();
    }

    @Test
    void providerFailureIsServiceUnavailable() {
        server.expect(requestTo(TOKEN_URL)).andRespond(withStatus(HttpStatus.UNAUTHORIZED));

        assertThatThrownBy(provider::token).isInstanceOf(ServiceUnavailableException.class);
    }

    @Test
    void responseWithoutTokenIsServiceUnavailable() {
        server.expect(requestTo(TOKEN_URL)).andRespond(withSuccess("{}", MediaType.APPLICATION_JSON));

        assertThatThrownBy(provider::token).isInstanceOf(ServiceUnavailableException.class);
    }
}
