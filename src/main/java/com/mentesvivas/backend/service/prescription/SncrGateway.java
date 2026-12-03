package com.mentesvivas.backend.service.prescription;

import java.util.List;

public interface SncrGateway {

    List<String> requestNotificationNumbers(String accessToken, PrescriberRegistration prescriber,
                                            String receiptType, int quantity);

    NumberRange requestWhiteRange(String accessToken, PrescriberRegistration prescriber, String receiptType,
                                  String platformCnpj);
}
