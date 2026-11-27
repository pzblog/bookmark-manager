package com.bookmark;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class ChromeImportIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    private String token;

    @BeforeEach
    void setUp() throws Exception {
        String email = "import_" + System.nanoTime() + "@example.com";
        String password = "Aa1" + Long.toHexString(System.nanoTime());
        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(registerBody(email, password)))
                .andExpect(jsonPath("$.code").value(200));
        MvcResult login = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(loginBody(email, password)))
                .andExpect(jsonPath("$.code").value(200))
                .andReturn();
        token = objectMapper.readTree(login.getResponse().getContentAsString())
                .path("data").path("token").asText();
    }

    @Test
    void previewAndConfirmImport() throws Exception {
        String icon = "data:image/png;base64,iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAYAAAAfFcSJAAAADUlEQVR42mP8z8BQDwAEhQGAhKmMIQAAAABJRU5ErkJggg==";
        String html = "<!DOCTYPE NETSCAPE-Bookmark-file-1>\n"
                + "<META HTTP-EQUIV=\"Content-Type\" CONTENT=\"text/html; charset=UTF-8\">\n"
                + "<TITLE>Bookmarks</TITLE>\n"
                + "<H1>Bookmarks</H1>\n"
                + "<DL><p>\n"
                + "  <DT><H3>书签栏</H3>\n"
                + "  <DL><p>\n"
                + "    <DT><H3>技术开发</H3>\n"
                + "    <DL><p>\n"
                + "      <DT><A HREF=\"https://github.com/\" ICON=\"" + icon + "\">GitHub</A>\n"
                + "      <DT><A HREF=\"https://github.com/\">GitHub Duplicate</A>\n"
                + "      <DT><A HREF=\"https://vuejs.org/\">Vue</A>\n"
                + "    </DL><p>\n"
                + "  </DL><p>\n"
                + "</DL><p>\n";

        MockMultipartFile file = new MockMultipartFile(
                "file",
                "bookmarks_2026_11_12.html",
                "text/html",
                html.getBytes(StandardCharsets.UTF_8)
        );

        MvcResult previewResult = mockMvc.perform(multipart("/api/import/chrome/preview")
                        .file(file)
                        .header("Authorization", "Bearer " + token))
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.data.importToken").isNotEmpty())
                .andExpect(jsonPath("$.data.importableCount").value(2))
                .andExpect(jsonPath("$.data.duplicateCount").value(1)) // 文件内重复 1 条
                .andReturn();

        String importToken = objectMapper.readTree(previewResult.getResponse().getContentAsString())
                .path("data").path("importToken").asText();

        Map<String, Object> confirm = new HashMap<>();
        confirm.put("importToken", importToken);
        confirm.put("batchSize", 1);
        JsonNode data = null;
        boolean finished = false;
        int guard = 0;
        while (!finished && guard++ < 10) {
            MvcResult confirmResult = mockMvc.perform(post("/api/import/chrome/confirm")
                            .header("Authorization", "Bearer " + token)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(confirm)))
                    .andExpect(jsonPath("$.code").value(200))
                    .andReturn();
            data = objectMapper.readTree(confirmResult.getResponse().getContentAsString()).path("data");
            finished = data.path("finished").asBoolean();
        }
        assertTrue(finished);
        assertEquals(2, data.path("successCount").asInt());
        assertTrue(data.path("duplicateCount").asInt() >= 1);

        MvcResult listResult = mockMvc.perform(
                        org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get("/api/websites")
                                .param("pageNum", "1")
                                .param("pageSize", "50")
                                .header("Authorization", "Bearer " + token))
                .andExpect(jsonPath("$.code").value(200))
                .andReturn();
        JsonNode list = objectMapper.readTree(listResult.getResponse().getContentAsString())
                .path("data").path("list");
        boolean foundGithub = false;
        for (JsonNode row : list) {
            if (row.path("websiteUrl").asText().startsWith("https://github.com")) {
                String favicon = row.path("faviconUrl").asText();
                assertFalse(favicon.startsWith("data:"));
                assertTrue(favicon.startsWith("http://")
                        || favicon.startsWith("https://")
                        || "/default-favicon.svg".equals(favicon));
                foundGithub = true;
            }
        }
        assertTrue(foundGithub);

        // 再次导入应全部记为重复可导入数为 0
        MockMultipartFile file2 = new MockMultipartFile(
                "file", "bookmarks.htm", "text/html", html.getBytes(StandardCharsets.UTF_8));
        mockMvc.perform(multipart("/api/import/chrome/preview")
                        .file(file2)
                        .header("Authorization", "Bearer " + token))
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.data.importableCount").value(0));
    }

    @Test
    void rejectNonHtmlExtension() throws Exception {
        MockMultipartFile file = new MockMultipartFile(
                "file", "bookmarks.txt", "text/plain", "hello".getBytes(StandardCharsets.UTF_8));
        mockMvc.perform(multipart("/api/import/chrome/preview")
                        .file(file)
                        .header("Authorization", "Bearer " + token))
                .andExpect(jsonPath("$.code").value(400));
    }

    private String registerBody(String email, String password) throws Exception {
        Map<String, Object> body = new HashMap<>();
        body.put("email", email);
        body.put("password", password);
        body.put("confirmPassword", password);
        return objectMapper.writeValueAsString(body);
    }

    private String loginBody(String email, String password) throws Exception {
        Map<String, Object> body = new HashMap<>();
        body.put("email", email);
        body.put("password", password);
        return objectMapper.writeValueAsString(body);
    }
}
