package com.mentesvivas.backend.service.prescription;

import java.util.List;

public interface SncrGateway {

    List<String> requestNotificationNumbers(PrescriberRegistration prescriber, String receiptType, int quantity);
}
