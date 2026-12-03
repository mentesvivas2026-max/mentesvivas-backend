package com.mentesvivas.backend.controller.prescription;

import com.jayway.jsonpath.JsonPath;
import com.mentesvivas.backend.service.prescription.NumberRange;
import com.mentesvivas.backend.service.prescription.SncrGateway;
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
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

import static com.mentesvivas.backend.support.AuthTestSupport.bearer;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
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
@TestPropertySource(properties = {
        "app.sncr.mode=ANVISA",
        "app.sncr.base-url=https://sncr.test/api-sncr",
        "app.sncr.platform-cnpj=11111111111111"
})
class SncrPoolNumberingTest {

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
    private SncrGateway gateway;

    private Account patient;
    private Account doctor;

    @BeforeEach
    void setUp() throws Exception {
        patient = accounts.patient("paciente@exemplo.com", "11144477735");
        doctor = accounts.doctor("dr.paulo@clinica.com", "12345678909", "Dr. Paulo Lima", true);
        mockMvc.perform(post("/api/doctor-links/invitations").header("Authorization", bearer(doctor.token()))
                .contentType(MediaType.APPLICATION_JSON).content("{\"email\":\"paciente@exemplo.com\"}"))
                .andExpect(status().isAccepted());
        String links = mockMvc.perform(get("/api/doctor-links").header("Authorization", bearer(patient.token())))
                .andReturn().getResponse().getContentAsString();
        mockMvc.perform(post("/api/doctor-links/" + JsonPath.read(links, "$[0].id") + "/accept")
                .header("Authorization", bearer(patient.token()))).andExpect(status().isOk());
        mockMvc.perform(post("/api/admin/drugs").header("Authorization", bearer(admin.token()))
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"name\":\"Clonazepam\",\"activeIngredient\":\"Clonazepam\","
                        + "\"therapeuticClass\":\"Benzodiazepinico\",\"controlled\":true}"))
                .andExpect(status().isCreated());
    }

    private String draft() throws Exception {
        String response = mockMvc.perform(post("/api/doctors/me/patients/" + patient.id() + "/prescriptions")
                        .header("Authorization", bearer(doctor.token())).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"type\":\"SPECIAL_CONTROL_B\",\"items\":[" + ITEM + "]}"))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        return JsonPath.read(response, "$.id");
    }

    private ResultActions sign(String prescriptionId) throws Exception {
        mockMvc.perform(post("/api/doctors/me/prescriptions/" + prescriptionId + "/signature-challenge")
                .header("Authorization", bearer(doctor.token()))).andExpect(status().isOk());
        return mockMvc.perform(post("/api/doctors/me/prescriptions/" + prescriptionId + "/sign")
                .header("Authorization", bearer(doctor.token())).contentType(MediaType.APPLICATION_JSON)
                .content("{\"password\":\"%s\",\"code\":\"%s\"}".formatted(AuthTestSupport.PASSWORD,
                        emails.lastCode())));
    }

    private static List<String> batch(int from, int count) {
        return java.util.stream.IntStream.range(from, from + count)
                .mapToObj(index -> "2412.1-00.%07d".formatted(index)).toList();
    }

    private ResultActions requestNumbers(int quantity) throws Exception {
        return mockMvc.perform(post("/api/doctors/me/sncr/numbers").header("Authorization", bearer(doctor.token()))
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"accessToken\":\"gov-token\",\"quantity\":" + quantity + "}"));
    }

    @Test
    void doctorRequestsNumbersAndSignaturesConsumeThePoolInOrder() throws Exception {
        when(gateway.requestNotificationNumbers(eq("gov-token"), any(), eq("NRB"), eq(10))).thenReturn(batch(1, 10));

        requestNumbers(10).andExpect(status().isCreated()).andExpect(jsonPath("$.received").value(10))
                .andExpect(jsonPath("$.available").value(10));
        sign(draft()).andExpect(status().isOk()).andExpect(jsonPath("$.sncrNumber").value("2412.1-00.0000001"));
        sign(draft()).andExpect(status().isOk()).andExpect(jsonPath("$.sncrNumber").value("2412.1-00.0000002"));

        mockMvc.perform(get("/api/doctors/me/sncr/numbers").header("Authorization", bearer(doctor.token())))
                .andExpect(status().isOk()).andExpect(jsonPath("$.available").value(8));
        verify(gateway, times(1)).requestNotificationNumbers(any(), any(), any(), anyInt());
    }

    @Test
    void theProviderIsAskedWithTheDoctorRegistration() throws Exception {
        when(gateway.requestNotificationNumbers(any(), any(), any(), anyInt())).thenReturn(batch(1, 10));

        requestNumbers(10).andExpect(status().isCreated());

        verify(gateway).requestNotificationNumbers(eq("gov-token"),
                org.mockito.ArgumentMatchers.argThat(p -> "CRM".equals(p.council()) && p.state() != null
                        && p.document() != null), eq("NRB"), eq(10));
    }

    @Test
    void signingWithAnEmptyPoolIsAConflictAndKeepsTheDraft() throws Exception {
        String id = draft();

        sign(id).andExpect(status().isConflict());

        mockMvc.perform(get("/api/doctors/me/prescriptions/" + id).header("Authorization", bearer(doctor.token())))
                .andExpect(jsonPath("$.status").value("DRAFT")).andExpect(jsonPath("$.sncrNumber").doesNotExist());
        verify(gateway, never()).requestNotificationNumbers(any(), any(), any(), anyInt());
    }

    @Test
    void quantityOutsideTheProviderRangeIsRejected() throws Exception {
        requestNumbers(9).andExpect(status().isBadRequest());
        requestNumbers(51).andExpect(status().isBadRequest());
        verify(gateway, never()).requestNotificationNumbers(any(), any(), any(), anyInt());
    }

    private String draftOf(String type, String drug) throws Exception {
        String response = mockMvc.perform(post("/api/doctors/me/patients/" + patient.id() + "/prescriptions")
                        .header("Authorization", bearer(doctor.token())).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"type\":\"" + type + "\",\"items\":[" + drug + "]}"))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        return JsonPath.read(response, "$.id");
    }

    @Test
    void whiteRangeIsStoredAndEachTypeConsumesItsOwnPool() throws Exception {
        when(gateway.requestWhiteRange(eq("gov-token"), any(), eq("RCE"), eq("11111111111111")))
                .thenReturn(new NumberRange("2602.6-53.0000001", "2602.6-53.0000020", 20));

        mockMvc.perform(post("/api/doctors/me/sncr/numbers").header("Authorization", bearer(doctor.token()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"accessToken\":\"gov-token\",\"type\":\"SPECIAL_WHITE\"}"))
                .andExpect(status().isCreated()).andExpect(jsonPath("$.received").value(20))
                .andExpect(jsonPath("$.receiptType").value("RCE"));

        sign(draftOf("SPECIAL_WHITE", ITEM)).andExpect(status().isOk())
                .andExpect(jsonPath("$.sncrNumber").value("2602.6-53.0000001"));
        sign(draftOf("RETENTION_WHITE", ITEM)).andExpect(status().isConflict());

        mockMvc.perform(get("/api/doctors/me/sncr/numbers?type=SPECIAL_WHITE")
                        .header("Authorization", bearer(doctor.token())))
                .andExpect(jsonPath("$.available").value(19));
    }

    @Test
    void commonTypeCannotBeRequested() throws Exception {
        mockMvc.perform(post("/api/doctors/me/sncr/numbers").header("Authorization", bearer(doctor.token()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"accessToken\":\"gov-token\",\"type\":\"COMMON\",\"quantity\":10}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void patientCannotRequestNumbers() throws Exception {
        mockMvc.perform(post("/api/doctors/me/sncr/numbers").header("Authorization", bearer(patient.token()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"accessToken\":\"gov-token\",\"quantity\":10}"))
                .andExpect(status().isForbidden());
    }
}
