package com.bookmark;

import com.bookmark.common.utils.UrlSecurityUtils;
import com.bookmark.security.JwtTokenProvider;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class BookmarkApiIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private JwtTokenProvider jwtTokenProvider;

    private String userAToken;
    private String userBToken;
    private long userAId;
    private String password;

    @BeforeEach
    void setUp() throws Exception {
        String suffix = String.valueOf(System.nanoTime());
        password = "Aa1" + Long.toHexString(System.nanoTime());
        userAToken = registerAndLogin("usera_" + suffix + "@example.com", password);
        userBToken = registerAndLogin("userb_" + suffix + "@example.com", password);
        userAId = jwtTokenProvider.getUserId(userAToken);
    }

    @Test
    void registerSuccessAndDuplicateEmail() throws Exception {
        String email = "dup_" + System.nanoTime() + "@example.com";
        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(registerBody(email, password)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.data.email").value(email));

        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(registerBody(email, password)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(409));
    }

    @Test
    void loginSuccessAndWrongPassword() throws Exception {
        String email = "login_" + System.nanoTime() + "@example.com";
        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(registerBody(email, password)))
                .andExpect(jsonPath("$.code").value(200));

        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(loginBody(email, password)))
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.data.token").isNotEmpty())
                .andExpect(jsonPath("$.data.expiresIn").value(86400));

        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(loginBody(email, password + "-mismatch")))
                .andExpect(jsonPath("$.code").value(401));
    }

    @Test
    void unauthorizedWithoutToken() throws Exception {
        mockMvc.perform(get("/api/categories"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(401));
    }

    @Test
    void expiredJwtShouldFail() throws Exception {
        String expired = io.jsonwebtoken.Jwts.builder()
                .setSubject(String.valueOf(userAId))
                .claim("email", "a@example.com")
                .setIssuedAt(new java.util.Date(System.currentTimeMillis() - 7200_000))
                .setExpiration(new java.util.Date(System.currentTimeMillis() - 3600_000))
                .signWith(io.jsonwebtoken.security.Keys.hmacShaKeyFor(
                        "bookmark-manager-test-secret-key-32bytes!!".getBytes()),
                        io.jsonwebtoken.SignatureAlgorithm.HS256)
                .compact();

        mockMvc.perform(get("/api/auth/me").header("Authorization", "Bearer " + expired))
                .andExpect(jsonPath("$.code").value(401));
    }

    @Test
    void categoryAndWebsiteLifecycle() throws Exception {
        Long categoryId = createCategory(userAToken, "Work");
        assertNotNull(categoryId);

        Long websiteId = createWebsite(userAToken, "GitHub", "https://github.com", categoryId);
        assertNotNull(websiteId);

        mockMvc.perform(get("/api/websites/search")
                        .param("keyword", "GitHub")
                        .header("Authorization", bearer(userAToken)))
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.data.total").value(1));

        Map<String, Object> update = new HashMap<>();
        update.put("websiteName", "GitHub Home");
        update.put("websiteUrl", "https://github.com");
        update.put("categoryId", categoryId);
        update.put("description", "code");
        mockMvc.perform(put("/api/websites/" + websiteId)
                        .header("Authorization", bearer(userAToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(update)))
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.data.websiteName").value("GitHub Home"));

        Map<String, Object> pin = new HashMap<>();
        pin.put("pinned", true);
        mockMvc.perform(put("/api/websites/" + websiteId + "/pin")
                        .header("Authorization", bearer(userAToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(pin)))
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.data.isPinned").value(1));

        Long category2 = createCategory(userAToken, "Life");
        Map<String, Object> sortCat = new HashMap<>();
        sortCat.put("ids", Arrays.asList(category2, categoryId));
        mockMvc.perform(put("/api/categories/sort")
                        .header("Authorization", bearer(userAToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(sortCat)))
                .andExpect(jsonPath("$.code").value(200));

        Long website2 = createWebsite(userAToken, "Example", "https://example.com", null);
        Map<String, Object> sortWeb = new HashMap<>();
        sortWeb.put("ids", Arrays.asList(website2, websiteId));
        mockMvc.perform(put("/api/websites/sort")
                        .header("Authorization", bearer(userAToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(sortWeb)))
                .andExpect(jsonPath("$.code").value(200));

        // 分类下仍有网址时不允许删除
        mockMvc.perform(delete("/api/categories/" + categoryId)
                        .header("Authorization", bearer(userAToken)))
                .andExpect(jsonPath("$.code").value(400));

        mockMvc.perform(delete("/api/websites/" + websiteId)
                        .header("Authorization", bearer(userAToken)))
                .andExpect(jsonPath("$.code").value(200));

        // 网址删除后，空分类可物理删除
        mockMvc.perform(delete("/api/categories/" + categoryId)
                        .header("Authorization", bearer(userAToken)))
                .andExpect(jsonPath("$.code").value(200));
    }

    @Test
    void userIsolation() throws Exception {
        Long categoryId = createCategory(userAToken, "Private");
        Long websiteId = createWebsite(userAToken, "Secret", "https://example.org", categoryId);

        mockMvc.perform(get("/api/websites/" + websiteId)
                        .header("Authorization", bearer(userBToken)))
                .andExpect(jsonPath("$.code").value(404));

        mockMvc.perform(get("/api/categories")
                        .header("Authorization", bearer(userBToken)))
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.data").isArray())
                .andExpect(jsonPath("$.data.length()").value(0));

        mockMvc.perform(delete("/api/websites/" + websiteId)
                        .header("Authorization", bearer(userBToken)))
                .andExpect(jsonPath("$.code").value(404));
    }

    @Test
    void faviconFailureStillSavesWebsite() throws Exception {
        // 使用合法公网域名；即使图标探测失败也应保存成功
        Long websiteId = createWebsite(userAToken, "Example", "https://example.com/path", null);
        mockMvc.perform(get("/api/websites/" + websiteId)
                        .header("Authorization", bearer(userAToken)))
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.data.websiteDomain").value("example.com"))
                .andExpect(jsonPath("$.data.faviconUrl").isNotEmpty());
    }

    @Test
    void urlSecurityRejectsPrivateOnlyOnServerFetch() {
        assertThrows(Exception.class, () -> UrlSecurityUtils.validateAndParseHttpUrl("http://localhost/admin", true));
        assertThrows(Exception.class, () -> UrlSecurityUtils.validateAndParseHttpUrl("http://127.0.0.1", true));
        assertThrows(Exception.class, () -> UrlSecurityUtils.validateAndParseHttpUrl("http://192.168.1.1", true));
        assertThrows(Exception.class, () -> UrlSecurityUtils.validateAndParseHttpUrl("http://172.16.2.210:3001/", true));

        assertEquals("http://172.16.2.210:3001/login?expired=true",
                UrlSecurityUtils.normalizeUrl("http://172.16.2.210:3001/login?expired=true", false));
        assertEquals("172.16.2.210",
                UrlSecurityUtils.extractDomain("http://172.16.2.210:3001/login", false));
        assertEquals("http://localhost/admin",
                UrlSecurityUtils.normalizeUrl("http://localhost/admin", false));

        assertTrue(UrlSecurityUtils.extractDomain("https://GitHub.com/path").equals("github.com"));
        assertEquals("https://github.com/", UrlSecurityUtils.normalizeUrl("https://GitHub.com"));
    }

    private String registerAndLogin(String email, String password) throws Exception {
        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(registerBody(email, password)))
                .andExpect(jsonPath("$.code").value(200));
        MvcResult result = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(loginBody(email, password)))
                .andExpect(jsonPath("$.code").value(200))
                .andReturn();
        JsonNode node = objectMapper.readTree(result.getResponse().getContentAsString());
        return node.path("data").path("token").asText();
    }

    private Long createCategory(String token, String name) throws Exception {
        Map<String, Object> body = new HashMap<>();
        body.put("categoryName", name);
        MvcResult result = mockMvc.perform(post("/api/categories")
                        .header("Authorization", bearer(token))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(body)))
                .andExpect(jsonPath("$.code").value(200))
                .andReturn();
        return objectMapper.readTree(result.getResponse().getContentAsString()).path("data").path("id").asLong();
    }

    private Long createWebsite(String token, String name, String url, Long categoryId) throws Exception {
        Map<String, Object> body = new HashMap<>();
        body.put("websiteName", name);
        body.put("websiteUrl", url);
        body.put("categoryId", categoryId);
        MvcResult result = mockMvc.perform(post("/api/websites")
                        .header("Authorization", bearer(token))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(body)))
                .andExpect(jsonPath("$.code").value(200))
                .andReturn();
        return objectMapper.readTree(result.getResponse().getContentAsString()).path("data").path("id").asLong();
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

    private String bearer(String token) {
        return "Bearer " + token;
    }
}
