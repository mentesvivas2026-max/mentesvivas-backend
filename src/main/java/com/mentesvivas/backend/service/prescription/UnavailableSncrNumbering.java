package com.mentesvivas.backend.service.prescription;

import com.mentesvivas.backend.entity.prescription.Prescription;
import com.mentesvivas.backend.entity.user.User;
import com.mentesvivas.backend.exception.common.ServiceUnavailableException;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

@Component
@ConditionalOnProperty(name = "app.sncr.mode", havingValue = "UNAVAILABLE", matchIfMissing = true)
public class UnavailableSncrNumbering implements SncrNumbering {

    @Override
    public String issue(Prescription prescription, User doctor) {
        throw new ServiceUnavailableException(
                "A numeracao oficial do SNCR nao esta disponivel. Tente novamente.", null);
    }
}
