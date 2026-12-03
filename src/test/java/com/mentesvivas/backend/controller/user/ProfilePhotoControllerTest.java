package com.mentesvivas.backend.controller.user;

import com.mentesvivas.backend.support.AuthTestSupport;
import com.mentesvivas.backend.support.ClearTemporaryStorage;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.annotation.Transactional;

import static com.mentesvivas.backend.support.AuthTestSupport.bearer;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@ExtendWith(ClearTemporaryStorage.class)
@AutoConfigureMockMvc
@Transactional
class ProfilePhotoControllerTest {

    private static final byte[] JPEG = {(byte) 0xFF, (byte) 0xD8, (byte) 0xFF, 1, 2, 3};
    private static final byte[] PNG = {(byte) 0x89, 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A, 9, 9};

    @Autowired
    private MockMvc mockMvc;
    @Autowired
    private AuthTestSupport auth;

    private String token;

    @BeforeEach
    void setUp() throws Exception {
        token = auth.registerAndLogin("mara@exemplo.com", "52998224725", "PATIENT");
    }

    @Test
    void uploadStoresThePhotoAndTheProfilePointsToIt() throws Exception {
        upload(new MockMultipartFile("file", "mara.jpg", "image/jpeg", JPEG))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.photoUrl").value("/api/users/me/photo"));

        mockMvc.perform(get("/api/users/me").header("Authorization", bearer(token)))
                .andExpect(jsonPath("$.photoUrl").value("/api/users/me/photo"));
        mockMvc.perform(get("/api/users/me/photo").header("Authorization", bearer(token)))
                .andExpect(status().isOk())
                .andExpect(content().contentType("image/jpeg"))
                .andExpect(header().string("X-Content-Type-Options", "nosniff"))
                .andExpect(content().bytes(JPEG));
    }

    @Test
    void theContentTypeComesFromTheFileSignatureNotFromTheClient() throws Exception {
        upload(new MockMultipartFile("file", "mara.jpg", "image/jpeg", PNG)).andExpect(status().isOk());

        mockMvc.perform(get("/api/users/me/photo").header("Authorization", bearer(token)))
                .andExpect(content().contentType("image/png"));
    }

    @Test
    void newUploadReplacesThePreviousPhoto() throws Exception {
        upload(new MockMultipartFile("file", "a.jpg", "image/jpeg", JPEG)).andExpect(status().isOk());
        upload(new MockMultipartFile("file", "b.png", "image/png", PNG)).andExpect(status().isOk());

        mockMvc.perform(get("/api/users/me/photo").header("Authorization", bearer(token)))
                .andExpect(content().bytes(PNG));
    }

    @Test
    void invalidFilesAreRejected() throws Exception {
        upload(new MockMultipartFile("file", "x.pdf", "application/pdf", "%PDF-1.7".getBytes()))
                .andExpect(status().isBadRequest());
        upload(new MockMultipartFile("file", "vazio.jpg", "image/jpeg", new byte[0]))
                .andExpect(status().isBadRequest());
        upload(new MockMultipartFile("file", "grande.jpg", "image/jpeg", bigJpeg()))
                .andExpect(status().isBadRequest());

        mockMvc.perform(get("/api/users/me/photo").header("Authorization", bearer(token)))
                .andExpect(status().isNotFound());
    }

    @Test
    void removeDeletesThePhotoAndClearsTheLink() throws Exception {
        upload(new MockMultipartFile("file", "a.jpg", "image/jpeg", JPEG)).andExpect(status().isOk());

        mockMvc.perform(delete("/api/users/me/photo").header("Authorization", bearer(token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.photoUrl").doesNotExist());

        mockMvc.perform(get("/api/users/me/photo").header("Authorization", bearer(token)))
                .andExpect(status().isNotFound());
    }

    @Test
    void settingAPhotoLinkDiscardsTheUploadedPhoto() throws Exception {
        upload(new MockMultipartFile("file", "a.jpg", "image/jpeg", JPEG)).andExpect(status().isOk());

        mockMvc.perform(patch("/api/users/me").header("Authorization", bearer(token))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"photoUrl\":\"https://fotos.exemplo.com/m.jpg\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.photoUrl").value("https://fotos.exemplo.com/m.jpg"));

        mockMvc.perform(get("/api/users/me/photo").header("Authorization", bearer(token)))
                .andExpect(status().isNotFound());
    }

    @Test
    void photoRoutesRequireAuthentication() throws Exception {
        mockMvc.perform(multipart("/api/users/me/photo").file(new MockMultipartFile("file", "a.jpg", "image/jpeg", JPEG)))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/users/me/photo")).andExpect(status().isUnauthorized());
        mockMvc.perform(delete("/api/users/me/photo")).andExpect(status().isUnauthorized());
    }

    private byte[] bigJpeg() {
        byte[] big = new byte[5 * 1024 * 1024 + 1];
        big[0] = (byte) 0xFF;
        big[1] = (byte) 0xD8;
        big[2] = (byte) 0xFF;
        return big;
    }

    private ResultActions upload(MockMultipartFile file) throws Exception {
        return mockMvc.perform(multipart("/api/users/me/photo").file(file).header("Authorization", bearer(token)));
    }
}
