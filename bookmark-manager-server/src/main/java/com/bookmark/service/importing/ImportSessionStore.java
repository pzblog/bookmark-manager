package com.bookmark.service.importing;

import com.bookmark.common.exception.BusinessException;
import com.bookmark.common.result.ResultCode;
import org.springframework.stereotype.Component;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * 预览结果临时会话（内存），确认导入时按 token + userId 校验，避免盲目信任前端传回的条目。
 */
@Component
public class ImportSessionStore {

    private static final long TTL_MS = 30 * 60 * 1000L;

    private final ConcurrentHashMap<String, Session> sessions = new ConcurrentHashMap<>();

    public String put(Long userId, ChromeBookmarkParser.ParseResult parseResult,
                      java.util.List<ImportReadyItem> readyItems,
                      int duplicateCount, int invalidCount) {
        cleanup();
        String token = UUID.randomUUID().toString().replace("-", "");
        Session session = new Session();
        session.userId = userId;
        session.createdAt = System.currentTimeMillis();
        session.filename = parseResult.getFilename();
        session.folderCount = parseResult.getFolderCount();
        session.duplicateCount = duplicateCount;
        session.invalidCount = invalidCount;
        session.readyItems = readyItems;
        sessions.put(token, session);
        return token;
    }

    /** 校验并读取会话，不删除；事务成功后再 {@link #remove} */
    public Session require(Long userId, String token) {
        cleanup();
        if (token == null || token.trim().isEmpty()) {
            throw new BusinessException("导入凭证无效，请重新上传文件");
        }
        String key = token.trim();
        Session session = sessions.get(key);
        if (session == null || session.isExpired()) {
            sessions.remove(key);
            throw new BusinessException("导入预览已过期，请重新上传文件");
        }
        if (!userId.equals(session.userId)) {
            throw new BusinessException(ResultCode.FORBIDDEN, "无权使用该导入凭证");
        }
        return session;
    }

    public void remove(String token) {
        if (token == null || token.trim().isEmpty()) {
            return;
        }
        sessions.remove(token.trim());
    }

    /** @deprecated 请改用 require + remove，避免事务失败后 token 丢失 */
    @Deprecated
    public Session take(Long userId, String token) {
        Session session = require(userId, token);
        remove(token);
        return session;
    }

    private void cleanup() {
        long now = System.currentTimeMillis();
        Iterator<Map.Entry<String, Session>> it = sessions.entrySet().iterator();
        while (it.hasNext()) {
            Map.Entry<String, Session> entry = it.next();
            if (now - entry.getValue().createdAt > TTL_MS) {
                it.remove();
            }
        }
    }

    public static class Session {
        private Long userId;
        private long createdAt;
        private String filename;
        private int folderCount;
        private int duplicateCount;
        private int invalidCount;
        private java.util.List<ImportReadyItem> readyItems;
        /** 分批导入游标 */
        private final AtomicInteger cursor = new AtomicInteger(0);
        private final AtomicInteger successCount = new AtomicInteger(0);
        private final AtomicInteger failedCount = new AtomicInteger(0);
        private final AtomicInteger confirmDuplicateCount = new AtomicInteger(0);
        /** 跨批次复用，避免逐条导入时反复查全部分类 */
        private boolean categoryCacheReady;
        private final Map<String, Long> categoryCache = new HashMap<>();
        /** 下一条写入的 sort_order；null 表示尚未初始化 */
        private Integer nextSortOrder;
        /** 本会话内按域名复用已解析的绝对图标 URL */
        private final Map<String, String> faviconByDomain = new HashMap<>();

        private boolean isExpired() {
            return System.currentTimeMillis() - createdAt > TTL_MS;
        }

        public boolean isCategoryCacheReady() {
            return categoryCacheReady;
        }

        public void setCategoryCacheReady(boolean categoryCacheReady) {
            this.categoryCacheReady = categoryCacheReady;
        }

        public Map<String, Long> getCategoryCache() {
            return categoryCache;
        }

        public Integer getNextSortOrder() {
            return nextSortOrder;
        }

        public void setNextSortOrder(Integer nextSortOrder) {
            this.nextSortOrder = nextSortOrder;
        }

        public Map<String, String> getFaviconByDomain() {
            return faviconByDomain;
        }

        public String getFilename() {
            return filename;
        }

        public int getFolderCount() {
            return folderCount;
        }

        public int getDuplicateCount() {
            return duplicateCount;
        }

        public int getInvalidCount() {
            return invalidCount;
        }

        public java.util.List<ImportReadyItem> getReadyItems() {
            return readyItems;
        }

        public AtomicInteger getCursor() {
            return cursor;
        }

        public AtomicInteger getSuccessCount() {
            return successCount;
        }

        public AtomicInteger getFailedCount() {
            return failedCount;
        }

        public AtomicInteger getConfirmDuplicateCount() {
            return confirmDuplicateCount;
        }
    }

    public static class ImportReadyItem {
        private String websiteName;
        private String websiteUrl;
        private String websiteDomain;
        private String categoryName;
        private String faviconUrl;

        public String getWebsiteName() {
            return websiteName;
        }

        public void setWebsiteName(String websiteName) {
            this.websiteName = websiteName;
        }

        public String getWebsiteUrl() {
            return websiteUrl;
        }

        public void setWebsiteUrl(String websiteUrl) {
            this.websiteUrl = websiteUrl;
        }

        public String getWebsiteDomain() {
            return websiteDomain;
        }

        public void setWebsiteDomain(String websiteDomain) {
            this.websiteDomain = websiteDomain;
        }

        public String getCategoryName() {
            return categoryName;
        }

        public void setCategoryName(String categoryName) {
            this.categoryName = categoryName;
        }

        public String getFaviconUrl() {
            return faviconUrl;
        }

        public void setFaviconUrl(String faviconUrl) {
            this.faviconUrl = faviconUrl;
        }
    }
}
