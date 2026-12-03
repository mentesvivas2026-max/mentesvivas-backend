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

import java.util.List;

@Component
@ConditionalOnProperty(name = "app.sncr.mode", havingValue = "ANVISA")
public class AnvisaSncrGateway implements SncrGateway {

    static final String PATH = "/api/v1/numeracoes/notificacao-receita";

    record NumberingRequest(String receita, String conselho, String uf, String documento, int quantidade) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    record NumberingResponse(List<String> numeracoesReceita, Integer saldoReceitas, String mensagem) {
    }

    private final RestClient restClient;
    private final SncrTokenProvider tokens;

    public AnvisaSncrGateway(@Qualifier("sncrRestClient") RestClient restClient, SncrTokenProvider tokens) {
        this.restClient = restClient;
        this.tokens = tokens;
    }

    @Override
    public List<String> requestNotificationNumbers(PrescriberRegistration prescriber, String receiptType,
                                                   int quantity) {
        NumberingRequest body = new NumberingRequest(receiptType, prescriber.council(), prescriber.state(),
                prescriber.document(), quantity);
        ResponseEntity<NumberingResponse> response = send(body);
        NumberingResponse payload = response.getBody();
        if (response.getStatusCode() == HttpStatus.NO_CONTENT || payload == null
                || payload.numeracoesReceita() == null) {
            return List.of();
        }
        return payload.numeracoesReceita();
    }

    private ResponseEntity<NumberingResponse> send(NumberingRequest body) {
        try {
            return restClient.post().uri(PATH).header("Authorization", "Bearer " + tokens.token())
                    .contentType(MediaType.APPLICATION_JSON).body(body).retrieve().toEntity(NumberingResponse.class);
        } catch (HttpStatusCodeException ex) {
            if (ex.getStatusCode() == HttpStatus.BAD_REQUEST) {
                throw new ConflictException("O SNCR nao reconheceu o prescritor ou o tipo de receita. "
                        + "Faca o primeiro acesso ao SNCR e confira o CRM e a UF do cadastro.");
            }
            throw new ServiceUnavailableException("O SNCR recusou ou nao atendeu o pedido de numeracao. "
                    + "Tente novamente.", ex);
        } catch (RestClientException ex) {
            throw new ServiceUnavailableException("Nao foi possivel falar com o SNCR agora. Tente novamente.", ex);
        }
    }
}
