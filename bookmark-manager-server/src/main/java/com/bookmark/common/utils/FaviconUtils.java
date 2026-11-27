package com.bookmark.common.utils;

import com.bookmark.common.constant.CommonConstant;
import org.springframework.util.StringUtils;

import java.util.Locale;

/**
 * 图标地址校验：仅允许 http(s) 绝对地址或站内默认相对路径，不存 base64。
 */
public final class FaviconUtils {

    public static final int MAX_FAVICON_LENGTH = 1024;

    private FaviconUtils() {
    }

    /**
     * 规范化并校验图标；不合法时返回默认图标。
     */
    public static String sanitize(String faviconUrl) {
        String normalized = normalize(faviconUrl);
        return normalized != null ? normalized : CommonConstant.DEFAULT_FAVICON;
    }

    /**
     * 规范化并校验图标；不合法返回 null。
     */
    public static String normalize(String faviconUrl) {
        if (!StringUtils.hasText(faviconUrl)) {
            return null;
        }
        String value = faviconUrl.trim();
        if (value.length() > MAX_FAVICON_LENGTH) {
            return null;
        }
        if (value.startsWith("/")) {
            return value;
        }
        String lower = value.toLowerCase(Locale.ROOT);
        if (lower.startsWith("data:")) {
            return null;
        }
        if (lower.startsWith("http://") || lower.startsWith("https://")) {
            try {
                // 仅校验格式；内网图标 URL 可入库，由浏览器加载，服务端不主动拉取
                UrlSecurityUtils.validateAndParseHttpUrl(value, false);
                return value;
            } catch (Exception e) {
                return null;
            }
        }
        return null;
    }

    public static boolean isUsable(String faviconUrl) {
        if (!StringUtils.hasText(faviconUrl)) {
            return false;
        }
        String value = faviconUrl.trim();
        if (CommonConstant.DEFAULT_FAVICON.equals(value)) {
            return false;
        }
        String normalized = normalize(value);
        return normalized != null && (normalized.startsWith("http://") || normalized.startsWith("https://"));
    }
}
