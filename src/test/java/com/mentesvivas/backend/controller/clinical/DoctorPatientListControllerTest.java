package com.mentesvivas.backend.controller.clinical;

import com.jayway.jsonpath.JsonPath;
import com.mentesvivas.backend.repository.user.UserRepository;
import com.mentesvivas.backend.support.ClearTemporaryStorage;
import com.mentesvivas.backend.support.LinkTestSupport;
import com.mentesvivas.backend.support.LinkTestSupport.Account;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.annotation.Transactional;

import static com.mentesvivas.backend.support.AuthTestSupport.bearer;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@ExtendWith(ClearTemporaryStorage.class)
@AutoConfigureMockMvc
@Transactional
class DoctorPatientListControllerTest {

    private static final String DIRECTORY = "/api/doctors/me/patients";

    @Autowired
    private MockMvc mockMvc;
    @Autowired
    private LinkTestSupport accounts;
    @Autowired
    private UserRepository users;
    @Autowired
    private EntityManager entityManager;

    private Account doctor;

    @BeforeEach
    void setUp() throws Exception {
        doctor = accounts.doctor("dr.paulo@clinica.com", "12345678909", "Dr. Paulo Lima", true);
        linkedPatient("jose@exemplo.com", "11144477735", "José Álvares");
        linkedPatient("maria@exemplo.com", "39053344705", "Maria Silva");
        linkedPatient("ana@exemplo.com", "52998224725", "Ana Souza");
    }

    private void linkedPatient(String email, String cpf, String name) throws Exception {
        Account patient = accounts.patient(email, cpf);
        var user = users.findByEmail(email).orElseThrow();
        user.setFullName(name);
        users.saveAndFlush(user);
        mockMvc.perform(post("/api/doctor-links/invitations").header("Authorization", bearer(doctor.token()))
                .contentType(MediaType.APPLICATION_JSON).content("{\"email\":\"" + email + "\"}"))
                .andExpect(status().isAccepted());
        String links = mockMvc.perform(get("/api/doctor-links").header("Authorization", bearer(patient.token())))
                .andReturn().getResponse().getContentAsString();
        String linkId = JsonPath.read(links, "$[0].id");
        mockMvc.perform(post("/api/doctor-links/" + linkId + "/accept")
                .header("Authorization", bearer(patient.token()))).andExpect(status().isOk());
    }

    private ResultActions list(String... params) throws Exception {
        entityManager.flush();
        var request = get(DIRECTORY).header("Authorization", bearer(doctor.token()));
        for (int index = 0; index < params.length; index += 2) {
            request = request.param(params[index], params[index + 1]);
        }
        return mockMvc.perform(request);
    }

    @Test
    void responseIsAPageWithTheTotalOfLinkedPatients() throws Exception {
        list().andExpect(status().isOk())
                .andExpect(jsonPath("$.items.length()").value(3))
                .andExpect(jsonPath("$.page").value(0))
                .andExpect(jsonPath("$.size").value(20))
                .andExpect(jsonPath("$.totalItems").value(3));
    }

    @Test
    void totalItemsCountsAllPatientsEvenWhenThePageIsSmall() throws Exception {
        list("size", "1").andExpect(status().isOk())
                .andExpect(jsonPath("$.items.length()").value(1))
                .andExpect(jsonPath("$.totalItems").value(3));
    }

    @Test
    void pagesDoNotRepeatPatientsAndTheLastOneIsPartial() throws Exception {
        list("size", "2", "page", "1").andExpect(status().isOk())
                .andExpect(jsonPath("$.items.length()").value(1))
                .andExpect(jsonPath("$.page").value(1))
                .andExpect(jsonPath("$.totalItems").value(3));
        list("size", "2", "page", "5").andExpect(status().isOk())
                .andExpect(jsonPath("$.items.length()").value(0))
                .andExpect(jsonPath("$.totalItems").value(3));
    }

    @Test
    void searchIgnoresAccentsAndCase() throws Exception {
        list("search", "jose alvares").andExpect(status().isOk())
                .andExpect(jsonPath("$.items.length()").value(1))
                .andExpect(jsonPath("$.items[0].name").value("José Álvares"))
                .andExpect(jsonPath("$.totalItems").value(1));
        list("search", "ÁLVARES").andExpect(jsonPath("$.totalItems").value(1));
    }

    @Test
    void searchMatchesPartOfTheNameAcrossAllPagesNotJustTheCurrentOne() throws Exception {
        list("search", "silva", "size", "1").andExpect(status().isOk())
                .andExpect(jsonPath("$.items.length()").value(1))
                .andExpect(jsonPath("$.items[0].name").value("Maria Silva"))
                .andExpect(jsonPath("$.totalItems").value(1));
    }

    @Test
    void blankSearchReturnsEveryone() throws Exception {
        list("search", "   ").andExpect(jsonPath("$.totalItems").value(3));
    }

    @Test
    void searchWithoutMatchesReturnsAnEmptyPage() throws Exception {
        list("search", "inexistente").andExpect(status().isOk())
                .andExpect(jsonPath("$.items.length()").value(0))
                .andExpect(jsonPath("$.totalItems").value(0));
    }

    @Test
    void invalidPageParametersAreRejected() throws Exception {
        list("page", "-1").andExpect(status().is4xxClientError());
        list("size", "0").andExpect(status().is4xxClientError());
        list("size", "101").andExpect(status().is4xxClientError());
    }

    @Test
    void patientsCannotUseTheDoctorDirectory() throws Exception {
        Account patient = accounts.patient("outro@exemplo.com", "86288366757");

        mockMvc.perform(get(DIRECTORY).header("Authorization", bearer(patient.token())))
                .andExpect(status().isForbidden());
    }
}
