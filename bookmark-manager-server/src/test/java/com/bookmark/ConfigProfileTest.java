package com.bookmark;

import org.junit.jupiter.api.Test;
import org.springframework.core.io.ClassPathResource;
import org.springframework.util.StreamUtils;

import java.nio.charset.StandardCharsets;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 不连接真实数据库，校验开发/生产配置文件结构。
 */
class ConfigProfileTest {

    @Test
    void applicationDevYamlShouldBeReadyForLocalProfile() throws Exception {
        String content = readClasspath("application-dev.yml");
        assertTrue(content.contains("YOUR_MYSQL_USERNAME"));
        assertTrue(content.contains("YOUR_MYSQL_PASSWORD"));
        assertTrue(content.contains("driver-class-name: com.mysql.cj.jdbc.Driver"));
        assertTrue(content.contains("mapper-locations: classpath:mapper/*.xml"));
        assertTrue(content.contains("type-aliases-package: com.bookmark.entity"));
        assertTrue(content.contains("expiration-ms: 86400000"));
        assertTrue(content.contains("allowed-origins"));
        assertTrue(content.contains("MAIL_HOST"));
        assertTrue(content.contains("log-impl: org.apache.ibatis.logging.slf4j.Slf4jImpl"));
        // 允许注释中出现启动参数说明，但 YAML 正文不应配置 spring.profiles.active
        assertFalse(hasNonCommentLineContaining(content, "spring.profiles.active"));
        assertFalse(content.contains("password: root"));
    }

    private boolean hasNonCommentLineContaining(String content, String keyword) {
        String[] lines = content.split("\\R");
        for (String line : lines) {
            String trimmed = line.trim();
            if (!trimmed.startsWith("#") && trimmed.contains(keyword)) {
                return true;
            }
        }
        return false;
    }

    @Test
    void applicationYmlShouldNotHardcodeMysqlPassword() throws Exception {
        String content = readClasspath("application.yml");
        assertFalse(content.contains("password: root"));
        assertFalse(content.contains("username: root"));
        assertTrue(content.contains("expiration-ms: 86400000"));
        assertTrue(content.contains("mapper-locations: classpath:mapper/*.xml"));
    }

    @Test
    void applicationProdYamlShouldAllowEnvOverrides() throws Exception {
        String content = readClasspath("application-prod.yml");
        // 支持 ${MYSQL_URL} 或 ${MYSQL_URL:默认值} 等形式
        assertTrue(content.contains("${MYSQL_URL"));
        assertTrue(content.contains("${MYSQL_USERNAME"));
        assertTrue(content.contains("${MYSQL_PASSWORD"));
        assertTrue(content.contains("${JWT_SECRET"));
        assertFalse(content.contains("password: root"));
    }

    private String readClasspath(String path) throws Exception {
        ClassPathResource resource = new ClassPathResource(path);
        return StreamUtils.copyToString(resource.getInputStream(), StandardCharsets.UTF_8);
    }
}
