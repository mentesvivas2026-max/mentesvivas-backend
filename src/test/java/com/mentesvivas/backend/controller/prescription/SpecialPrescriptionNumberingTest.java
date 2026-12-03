package com.mentesvivas.backend.controller.prescription;

import com.jayway.jsonpath.JsonPath;
import com.mentesvivas.backend.exception.common.ServiceUnavailableException;
import com.mentesvivas.backend.service.prescription.DocumentSigner;
import com.mentesvivas.backend.service.prescription.SignatureResult;
import com.mentesvivas.backend.service.prescription.SncrNumbering;
import com.mentesvivas.backend.support.AdminTestSupport;
import com.mentesvivas.backend.support.AuthTestSupport;
import com.mentesvivas.backend.support.CapturedEmailSender;
import com.mentesvivas.backend.support.ClearTemporaryStorage;
import com.mentesvivas.backend.support.LinkTestSupport;
import com.mentesvivas.backend.support.LinkTestSupport.Account;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.annotation.Transactional;

import static com.mentesvivas.backend.support.AuthTestSupport.bearer;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@ExtendWith(ClearTemporaryStorage.class)
@AutoConfigureMockMvc
@Transactional
class SpecialPrescriptionNumberingTest {

    private static final String ITEM = """
            {"medicationName":"Clonazepam","presentation":"2 mg comprimido","dose":"1 comprimido","route":"Oral",
             "frequency":"a noite","duration":"30 dias","quantity":"30 comprimidos"}""";

    @Autowired
    private MockMvc mockMvc;
    @Autowired
    private LinkTestSupport accounts;
    @Autowired
    private AdminTestSupport admin;
    @Autowired
    private CapturedEmailSender emails;
    @MockitoBean
    private SncrNumbering numbering;
    @MockitoBean
    private DocumentSigner signer;

    private Account patient;
    private Account doctor;
    private String prescriptionId;

    @BeforeEach
    void setUp() throws Exception {
        patient = accounts.patient("paciente@exemplo.com", "11144477735");
        doctor = accounts.doctor("dr.paulo@clinica.com", "12345678909", "Dr. Paulo Lima", true);
        link();
        addControlledDrug();
        prescriptionId = createSpecialDraft();
        when(signer.sign(any(), any())).thenReturn(new SignatureResult("SIMULADA-TESTE", true));
    }

    private void link() throws Exception {
        mockMvc.perform(post("/api/doctor-links/invitations").header("Authorization", bearer(doctor.token()))
                .contentType(MediaType.APPLICATION_JSON).content("{\"email\":\"paciente@exemplo.com\"}"))
                .andExpect(status().isAccepted());
        String links = mockMvc.perform(get("/api/doctor-links").header("Authorization", bearer(patient.token())))
                .andReturn().getResponse().getContentAsString();
        String id = JsonPath.read(links, "$[0].id");
        mockMvc.perform(post("/api/doctor-links/" + id + "/accept").header("Authorization", bearer(patient.token())))
                .andExpect(status().isOk());
    }

    private void addControlledDrug() throws Exception {
        mockMvc.perform(post("/api/admin/drugs").header("Authorization", bearer(admin.token()))
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"name\":\"Clonazepam\",\"activeIngredient\":\"Clonazepam\","
                        + "\"therapeuticClass\":\"Benzodiazepinico\",\"controlled\":true}"))
                .andExpect(status().isCreated());
    }

    private String createSpecialDraft() throws Exception {
        String response = mockMvc.perform(post("/api/doctors/me/patients/" + patient.id() + "/prescriptions")
                        .header("Authorization", bearer(doctor.token())).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"type\":\"SPECIAL_CONTROL_B\",\"items\":[" + ITEM + "]}"))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        return JsonPath.read(response, "$.id");
    }

    private ResultActions challengeAndSign() throws Exception {
        mockMvc.perform(post("/api/doctors/me/prescriptions/" + prescriptionId + "/signature-challenge")
                .header("Authorization", bearer(doctor.token()))).andExpect(status().isOk());
        return mockMvc.perform(post("/api/doctors/me/prescriptions/" + prescriptionId + "/sign")
                .header("Authorization", bearer(doctor.token())).contentType(MediaType.APPLICATION_JSON)
                .content("{\"password\":\"%s\",\"code\":\"%s\"}".formatted(AuthTestSupport.PASSWORD,
                        emails.lastCode())));
    }

    private ResultActions doctorGet() throws Exception {
        return mockMvc.perform(get("/api/doctors/me/prescriptions/" + prescriptionId)
                .header("Authorization", bearer(doctor.token())));
    }

    @Test
    void unavailableNumberingKeepsTheDraftAndNeverSignsWithoutTheNumber() throws Exception {
        when(numbering.issue(any(), any()))
                .thenThrow(new ServiceUnavailableException("A numeracao oficial do SNCR nao esta disponivel.", null));

        challengeAndSign().andExpect(status().isServiceUnavailable());

        doctorGet().andExpect(jsonPath("$.status").value("DRAFT"))
                .andExpect(jsonPath("$.sncrNumber").doesNotExist())
                .andExpect(jsonPath("$.lastSignatureError").value(org.hamcrest.Matchers.containsString("SNCR")));
        verify(signer, never()).sign(any(), any());
    }

    @Test
    void retryAfterTheNumberingRecoversSignsWithTheIssuedNumber() throws Exception {
        when(numbering.issue(any(), any()))
                .thenThrow(new ServiceUnavailableException("A numeracao oficial do SNCR nao esta disponivel.", null))
                .thenReturn("SNCR-0001");

        challengeAndSign().andExpect(status().isServiceUnavailable());
        challengeAndSign().andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("SIGNED"))
                .andExpect(jsonPath("$.sncrNumber").value("SNCR-0001"))
                .andExpect(jsonPath("$.lastSignatureError").doesNotExist());
    }

    @Test
    void retryAfterASignatureFailureReusesTheNumberAlreadyIssued() throws Exception {
        when(numbering.issue(any(), any())).thenReturn("SNCR-0002");
        when(signer.sign(any(), any()))
                .thenThrow(new ServiceUnavailableException("Assinatura indisponivel.", null))
                .thenReturn(new SignatureResult("SIMULADA-TESTE", true));

        challengeAndSign().andExpect(status().isServiceUnavailable());
        doctorGet().andExpect(jsonPath("$.status").value("DRAFT"))
                .andExpect(jsonPath("$.sncrNumber").value("SNCR-0002"));

        challengeAndSign().andExpect(status().isOk()).andExpect(jsonPath("$.sncrNumber").value("SNCR-0002"));
        verify(numbering, times(1)).issue(any(), any());
    }

    @Test
    void numberedDraftCannotBeSwitchedBackToACommonPrescription() throws Exception {
        when(numbering.issue(any(), any())).thenReturn("SNCR-0003");
        when(signer.sign(any(), any())).thenThrow(new ServiceUnavailableException("Assinatura indisponivel.", null));
        challengeAndSign().andExpect(status().isServiceUnavailable());

        mockMvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders
                        .put("/api/doctors/me/prescriptions/" + prescriptionId)
                        .header("Authorization", bearer(doctor.token())).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"type\":\"COMMON\",\"items\":[]}"))
                .andExpect(status().isConflict());
    }

    @Test
    void commonPrescriptionNeverAsksForANumber() throws Exception {
        String response = mockMvc.perform(post("/api/doctors/me/patients/" + patient.id() + "/prescriptions")
                        .header("Authorization", bearer(doctor.token())).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"items\":[{\"medicationName\":\"Losartana\",\"presentation\":\"50 mg\","
                                + "\"dose\":\"1\",\"route\":\"Oral\",\"frequency\":\"12/12h\","
                                + "\"duration\":\"30 dias\",\"quantity\":\"60\"}]}"))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        prescriptionId = JsonPath.read(response, "$.id");

        challengeAndSign().andExpect(status().isOk()).andExpect(jsonPath("$.type").value("COMMON"));
        verify(numbering, never()).issue(any(), any());
    }
}
