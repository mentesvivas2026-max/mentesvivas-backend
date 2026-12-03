package com.mentesvivas.backend.controller.prescription;

import com.mentesvivas.backend.dto.prescription.SncrNumbersRequest;
import com.mentesvivas.backend.dto.prescription.SncrPoolResponse;
import com.mentesvivas.backend.entity.prescription.PrescriptionType;
import com.mentesvivas.backend.service.prescription.SncrNumberRequestService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/doctors/me/sncr/numbers")
@RequiredArgsConstructor
@ConditionalOnProperty(name = "app.sncr.mode", havingValue = "ANVISA")
public class DoctorSncrController {

    private final SncrNumberRequestService numbers;

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public SncrPoolResponse request(@Valid @RequestBody SncrNumbersRequest body) {
        return numbers.request(body);
    }

    @GetMapping
    public SncrPoolResponse pool(@RequestParam(required = false) PrescriptionType type) {
        return numbers.pool(type);
    }
}
