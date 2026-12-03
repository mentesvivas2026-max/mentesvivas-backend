package com.mentesvivas.backend.service.prescription;

import com.mentesvivas.backend.exception.common.ConflictException;
import com.mentesvivas.backend.exception.common.ServiceUnavailableException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.jsonPath;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

class AnvisaSncrGatewayTest {

    private static final String URL = "https://sncr.test/api-sncr" + AnvisaSncrGateway.PATH;
    private static final PrescriberRegistration DOCTOR = new PrescriberRegistration("CRM", "SP", "654321");

    private MockRestServiceServer server;
    private AnvisaSncrGateway gateway;

    @BeforeEach
    void setUp() {
        RestClient.Builder builder = RestClient.builder().baseUrl("https://sncr.test/api-sncr");
        server = MockRestServiceServer.bindTo(builder).build();
        gateway = new AnvisaSncrGateway(builder.build());
    }

    @Test
    void sendsThePrescriberAndReturnsTheAuthorizedNumbers() {
        server.expect(requestTo(URL)).andExpect(method(HttpMethod.POST))
                .andExpect(header("Authorization", "Bearer token-1"))
                .andExpect(jsonPath("$.receita").value("NRB"))
                .andExpect(jsonPath("$.conselho").value("CRM"))
                .andExpect(jsonPath("$.uf").value("SP"))
                .andExpect(jsonPath("$.documento").value("654321"))
                .andExpect(jsonPath("$.quantidade").value(25))
                .andRespond(withStatus(HttpStatus.CREATED).contentType(MediaType.APPLICATION_JSON).body("""
                        {"numeracoesReceita":["2411.1-00.0000001","2411.1-00.0000002"],"saldoReceitas":49,
                         "mensagem":"Saldo inferior a 50 receitas disponiveis.","campoNovo":1}
                        """));

        assertThat(gateway.requestNotificationNumbers("token-1", DOCTOR, "NRB", 25))
                .containsExactly("2411.1-00.0000001", "2411.1-00.0000002");
        server.verify();
    }

    @Test
    void noContentMeansThereIsNoAuthorizedNumbering() {
        server.expect(requestTo(URL)).andRespond(withStatus(HttpStatus.NO_CONTENT));

        assertThat(gateway.requestNotificationNumbers("token-1", DOCTOR, "NRB", 50)).isEmpty();
    }

    @Test
    void numbersSentAsABracketedStringAreAlsoAccepted() {
        server.expect(requestTo(URL)).andRespond(withSuccess(
                "{\"numeracoesReceita\":\"[2411.1-00.0000001, 2411.1-00.0000002]\",\"saldoReceitas\":49}",
                MediaType.APPLICATION_JSON));

        assertThat(gateway.requestNotificationNumbers("token-1", DOCTOR, "NRB", 10))
                .containsExactly("2411.1-00.0000001", "2411.1-00.0000002");
    }

    @Test
    void badRequestIsAConflictWithoutEchoingTheProviderBody() {
        server.expect(requestTo(URL)).andRespond(withStatus(HttpStatus.BAD_REQUEST)
                .contentType(MediaType.APPLICATION_JSON).body("{\"mensagem\":\"Prescritor 654321 sem saldo\"}"));

        assertThatThrownBy(() -> gateway.requestNotificationNumbers("token-1", DOCTOR, "NRB", 50))
                .isInstanceOf(ConflictException.class)
                .hasMessageContaining("Vigilancia Sanitaria").hasMessageNotContaining("654321");
    }

    @Test
    void registrationDifferentFromTheAuthenticatedOneIsAConflict() {
        server.expect(requestTo(URL)).andRespond(withStatus(HttpStatus.NOT_FOUND));

        assertThatThrownBy(() -> gateway.requestNotificationNumbers("token-1", DOCTOR, "NRB", 50))
                .isInstanceOf(ConflictException.class).hasMessageContaining("gov.br");
    }

    @Test
    void expiredOrRefusedTokenAsksTheDoctorToLogInAgain() {
        server.expect(requestTo(URL)).andRespond(withStatus(HttpStatus.UNAUTHORIZED));
        server.expect(requestTo(URL)).andRespond(withStatus(HttpStatus.FORBIDDEN));

        assertThatThrownBy(() -> gateway.requestNotificationNumbers("token-1", DOCTOR, "NRB", 50))
                .isInstanceOf(ConflictException.class).hasMessageContaining("gov.br");
        assertThatThrownBy(() -> gateway.requestNotificationNumbers("token-1", DOCTOR, "NRB", 50))
                .isInstanceOf(ConflictException.class);
    }

    @Test
    void serverErrorsAreServiceUnavailable() {
        server.expect(requestTo(URL)).andRespond(withStatus(HttpStatus.INTERNAL_SERVER_ERROR));

        assertThatThrownBy(() -> gateway.requestNotificationNumbers("token-1", DOCTOR, "NRB", 50))
                .isInstanceOf(ServiceUnavailableException.class);
    }

    @Test
    void emptyBodyOnSuccessIsTreatedAsNoNumbers() {
        server.expect(requestTo(URL)).andRespond(withSuccess("{}", MediaType.APPLICATION_JSON));

        assertThat(gateway.requestNotificationNumbers("token-1", DOCTOR, "NRB", 50)).isEqualTo(List.of());
    }

    private static final String WHITE_URL = "https://sncr.test/api-sncr" + AnvisaSncrGateway.WHITE_PATH;

    @Test
    void whiteRangeRequestSendsThePrescriberAndThePlatformCnpj() {
        server.expect(requestTo(WHITE_URL)).andExpect(method(HttpMethod.POST))
                .andExpect(header("Authorization", "Bearer token-1"))
                .andExpect(jsonPath("$.conselho").value("CRM"))
                .andExpect(jsonPath("$.tipo").value("RCE"))
                .andExpect(jsonPath("$.documento").value("654321"))
                .andExpect(jsonPath("$.uf").value("SP"))
                .andExpect(jsonPath("$.cnpj").value("11111111111111"))
                .andRespond(withStatus(HttpStatus.CREATED).contentType(MediaType.APPLICATION_JSON).body("""
                        {"inicio":"2602.6-53.0000001","fim":"2602.6-53.0001000","quantidade":1000,
                         "mensagem":"Numeracao gerada com sucesso."}"""));

        NumberRange range = gateway.requestWhiteRange("token-1", DOCTOR, "RCE", "11111111111111");

        assertThat(range).isEqualTo(new NumberRange("2602.6-53.0000001", "2602.6-53.0001000", 1000));
        server.verify();
    }

    @Test
    void whiteRangeLimitReachedIsAConflictWithItsOwnMessage() {
        server.expect(requestTo(WHITE_URL)).andRespond(withStatus(HttpStatus.BAD_REQUEST));

        assertThatThrownBy(() -> gateway.requestWhiteRange("token-1", DOCTOR, "RET", "11111111111111"))
                .isInstanceOf(ConflictException.class).hasMessageContaining("3 solicitacoes");
    }

    @Test
    void whiteRangeServerErrorIsServiceUnavailable() {
        server.expect(requestTo(WHITE_URL)).andRespond(withStatus(HttpStatus.BAD_GATEWAY));

        assertThatThrownBy(() -> gateway.requestWhiteRange("token-1", DOCTOR, "RCE", "11111111111111"))
                .isInstanceOf(ServiceUnavailableException.class);
    }
}
