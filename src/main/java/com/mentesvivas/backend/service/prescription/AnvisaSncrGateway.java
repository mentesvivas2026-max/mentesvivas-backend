package com.mentesvivas.backend.service.prescription;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.mentesvivas.backend.exception.common.ConflictException;
import com.mentesvivas.backend.exception.common.ServiceUnavailableException;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpStatusCodeException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import java.util.Arrays;
import java.util.List;

@Component
@ConditionalOnProperty(name = "app.sncr.mode", havingValue = "ANVISA")
public class AnvisaSncrGateway implements SncrGateway {

    static final String PATH = "/api/v1/numeracoes/notificacao-receita";

    record NumberingRequest(String receita, String conselho, String uf, String documento, int quantidade) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    record NumberingResponse(Object numeracoesReceita, Integer saldoReceitas, String mensagem) {
    }

    private final RestClient restClient;

    public AnvisaSncrGateway(@Qualifier("sncrRestClient") RestClient restClient) {
        this.restClient = restClient;
    }

    @Override
    public List<String> requestNotificationNumbers(String accessToken, PrescriberRegistration prescriber,
                                                   String receiptType, int quantity) {
        NumberingRequest body = new NumberingRequest(receiptType, prescriber.council(), prescriber.state(),
                prescriber.document(), quantity);
        NumberingResponse payload = send(accessToken, body).getBody();
        return payload == null ? List.of() : numbersOf(payload.numeracoesReceita());
    }

    private ResponseEntity<NumberingResponse> send(String accessToken, NumberingRequest body) {
        try {
            return restClient.post().uri(PATH).header("Authorization", "Bearer " + accessToken)
                    .contentType(MediaType.APPLICATION_JSON).body(body).retrieve().toEntity(NumberingResponse.class);
        } catch (HttpStatusCodeException ex) {
            throw translate(ex);
        } catch (RestClientException ex) {
            throw new ServiceUnavailableException("Nao foi possivel falar com o SNCR agora. Tente novamente.", ex);
        }
    }

    private RuntimeException translate(HttpStatusCodeException ex) {
        HttpStatus status = HttpStatus.resolve(ex.getStatusCode().value());
        if (status == HttpStatus.UNAUTHORIZED || status == HttpStatus.FORBIDDEN) {
            return new ConflictException("A autenticacao no gov.br expirou ou foi recusada. Entre novamente e repita.");
        }
        if (status == HttpStatus.NOT_FOUND) {
            return new ConflictException("O CRM e a UF do cadastro nao correspondem a inscricao ativa da conta "
                    + "gov.br usada no SNCR.");
        }
        if (status == HttpStatus.BAD_REQUEST) {
            return new ConflictException("O SNCR recusou o pedido: confira a quantidade, o limite diario de 50 "
                    + "numeracoes e se a Vigilancia Sanitaria autorizou numeracao para este tipo de receita.");
        }
        return new ServiceUnavailableException("O SNCR nao atendeu o pedido de numeracao. Tente novamente.", ex);
    }

    private List<String> numbersOf(Object raw) {
        if (raw instanceof List<?> list) {
            return list.stream().map(String::valueOf).map(String::trim).filter(text -> !text.isEmpty()).toList();
        }
        if (raw instanceof String text) {
            return Arrays.stream(text.replace("[", "").replace("]", "").split(","))
                    .map(String::trim).filter(item -> !item.isEmpty()).toList();
        }
        return List.of();
    }
}
