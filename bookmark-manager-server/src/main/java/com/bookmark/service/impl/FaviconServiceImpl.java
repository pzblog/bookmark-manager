package com.bookmark.service.impl;

import com.bookmark.common.constant.CommonConstant;
import com.bookmark.common.utils.UrlSecurityUtils;
import com.bookmark.entity.BookmarkIconCache;
import com.bookmark.mapper.IconCacheMapper;
import com.bookmark.service.FaviconService;
import com.bookmark.vo.FaviconPreviewVO;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.jsoup.Jsoup;
import org.jsoup.nodes.Document;
import org.jsoup.nodes.Element;
import org.jsoup.select.Elements;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.InetAddress;
import java.net.URI;
import java.net.URL;
import java.net.UnknownHostException;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

@Slf4j
@Service
@RequiredArgsConstructor
public class FaviconServiceImpl implements FaviconService {

    private final IconCacheMapper iconCacheMapper;

    @Value("${bookmark.favicon.connect-timeout-ms:2000}")
    private int connectTimeoutMs;

    @Value("${bookmark.favicon.read-timeout-ms:2000}")
    private int readTimeoutMs;

    /** 单次解析总耗时上限，超时立即回默认图标 */
    @Value("${bookmark.favicon.total-timeout-ms:4000}")
    private int totalTimeoutMs;

    @Value("${bookmark.favicon.max-redirects:2}")
    private int maxRedirects;

    @Value("${bookmark.favicon.max-response-bytes:1048576}")
    private int maxResponseBytes;

    @Override
    public FaviconPreviewVO preview(String url) {
        // 预览入口允许解析内网 URL；若主机不可被服务端访问则直接返回默认图标，避免弹错误
        String normalized = UrlSecurityUtils.normalizeUrl(url, false);
        String domain = UrlSecurityUtils.extractDomain(normalized, false);
        if (!UrlSecurityUtils.isSafeForServerFetch(domain)) {
            return defaultPreview(normalized, domain);
        }
        BookmarkIconCache cache = iconCacheMapper.findByDomain(domain);
        if (cache != null && cache.getFetchStatus() != null
                && cache.getFetchStatus() == CommonConstant.ICON_FETCH_SUCCESS
                && StringUtils.hasText(cache.getFaviconUrl())
                && !isDefaultFavicon(cache.getFaviconUrl())) {
            return FaviconPreviewVO.builder()
                    .websiteUrl(normalized)
                    .websiteDomain(domain)
                    .faviconUrl(cache.getFaviconUrl())
                    .fromCache(true)
                    .build();
        }
        String favicon;
        try {
            favicon = resolveFavicon(normalized);
        } catch (Exception e) {
            log.debug("Favicon preview failed, use default. url={}, reason={}", normalized, e.getMessage());
            favicon = CommonConstant.DEFAULT_FAVICON;
        }
        return FaviconPreviewVO.builder()
                .websiteUrl(normalized)
                .websiteDomain(domain)
                .faviconUrl(favicon)
                .fromCache(false)
                .build();
    }

    private FaviconPreviewVO defaultPreview(String websiteUrl, String domain) {
        return FaviconPreviewVO.builder()
                .websiteUrl(websiteUrl)
                .websiteDomain(domain)
                .faviconUrl(CommonConstant.DEFAULT_FAVICON)
                .fromCache(false)
                .build();
    }

    @Override
    public String resolveFaviconFromCache(String url) {
        try {
            String normalized = UrlSecurityUtils.normalizeUrl(url);
            String domain = UrlSecurityUtils.extractDomain(normalized);
            BookmarkIconCache cache = iconCacheMapper.findByDomain(domain);
            if (cache != null && cache.getFetchStatus() != null
                    && cache.getFetchStatus() == CommonConstant.ICON_FETCH_SUCCESS
                    && StringUtils.hasText(cache.getFaviconUrl())
                    && !isDefaultFavicon(cache.getFaviconUrl())) {
                return cache.getFaviconUrl();
            }
        } catch (Exception e) {
            log.debug("Resolve favicon from cache failed: {}", e.getMessage());
        }
        return null;
    }

    @Override
    public String resolveFavicon(String url) {
        String normalized = UrlSecurityUtils.normalizeUrl(url);
        String domain = UrlSecurityUtils.extractDomain(normalized);

        String cached = resolveFaviconFromCache(normalized);
        if (cached != null) {
            return cached;
        }
        BookmarkIconCache cache = iconCacheMapper.findByDomain(domain);
        long deadlineMs = System.currentTimeMillis() + Math.max(totalTimeoutMs, 500);

        String faviconUrl = null;

        // 1. 优先解析页面 link / meta 中的图标绝对地址
        if (!isTimedOut(deadlineMs)) {
            try {
                faviconUrl = extractIconFromHtml(normalized, deadlineMs);
            } catch (Exception e) {
                log.debug("Parse page icon failed for url={}, reason={}", normalized, e.getMessage());
            }
        }

        // 2. 回退网站根路径 favicon.ico（剩余时间不够则跳过，直接默认图）
        if (faviconUrl == null && remainingMs(deadlineMs) >= 500) {
            try {
                URI uri = URI.create(normalized);
                String originFavicon = uri.getScheme() + "://" + uri.getHost()
                        + (uri.getPort() > 0 ? ":" + uri.getPort() : "") + "/favicon.ico";
                if (isReachableImage(originFavicon, deadlineMs)) {
                    faviconUrl = originFavicon;
                }
            } catch (Exception e) {
                log.debug("Origin favicon failed for domain={}", domain);
            }
        }

        if (faviconUrl == null) {
            faviconUrl = CommonConstant.DEFAULT_FAVICON;
            saveCache(domain, faviconUrl, CommonConstant.ICON_FETCH_FAILED, cache);
        } else {
            saveCache(domain, faviconUrl, CommonConstant.ICON_FETCH_SUCCESS, cache);
        }
        return faviconUrl;
    }

    private boolean isTimedOut(long deadlineMs) {
        return System.currentTimeMillis() >= deadlineMs;
    }

    private long remainingMs(long deadlineMs) {
        return deadlineMs - System.currentTimeMillis();
    }

    /** 本次 HTTP 使用的超时，不超过剩余总预算 */
    private int cappedTimeoutMs(long deadlineMs) {
        long remain = remainingMs(deadlineMs);
        if (remain <= 0) {
            return 1;
        }
        return (int) Math.min(Math.min(connectTimeoutMs, readTimeoutMs), remain);
    }

    /**
     * 抓取页面 HTML，按优先级取 link/meta 中的图标，并解析为绝对 URL。
     */
    private String extractIconFromHtml(String pageUrl, long deadlineMs) throws IOException {
        String html = fetchHtml(pageUrl, deadlineMs);
        if (!StringUtils.hasText(html)) {
            return null;
        }
        Document doc = Jsoup.parse(html, pageUrl);
        List<String> candidates = new ArrayList<>();

        // link 图标（含 apple-touch-icon、shortcut icon 等）
        Elements links = doc.select(
                "link[rel~=icon], link[rel=apple-touch-icon], link[rel=apple-touch-icon-precomposed], link[rel=shortcut icon]");
        for (Element link : links) {
            String abs = firstAbsUrl(link, "href");
            if (StringUtils.hasText(abs)) {
                candidates.add(abs);
            }
        }

        // meta 中的图标/分享图
        for (Element meta : doc.select(
                "meta[property=og:image], meta[property=og:image:url], meta[name=twitter:image], meta[name=twitter:image:src], meta[itemprop=image]")) {
            String abs = firstAbsUrl(meta, "content");
            if (StringUtils.hasText(abs)) {
                candidates.add(abs);
            }
        }

        Set<String> unique = new LinkedHashSet<>();
        for (String candidate : candidates) {
            String normalizedIcon = normalizeHttpUrl(candidate);
            if (normalizedIcon != null) {
                unique.add(normalizedIcon);
            }
        }

        // 直接采用页面声明的绝对地址（已做协议/主机安全校验），不再强制探测可达性
        for (String candidate : unique) {
            if (isSafeHttpUrl(candidate)) {
                return candidate;
            }
        }
        return null;
    }

    private String firstAbsUrl(Element element, String attr) {
        if (element == null || !element.hasAttr(attr)) {
            return null;
        }
        String abs = element.absUrl(attr);
        if (StringUtils.hasText(abs)) {
            return abs.trim();
        }
        String raw = element.attr(attr);
        return StringUtils.hasText(raw) ? raw.trim() : null;
    }

    private String normalizeHttpUrl(String value) {
        if (!StringUtils.hasText(value)) {
            return null;
        }
        String trimmed = value.trim();
        if (trimmed.startsWith("//")) {
            trimmed = "https:" + trimmed;
        }
        if (!trimmed.toLowerCase(Locale.ROOT).startsWith("http://")
                && !trimmed.toLowerCase(Locale.ROOT).startsWith("https://")) {
            return null;
        }
        try {
            URL url = new URL(trimmed);
            validateExternalUrl(url);
            return url.toString();
        } catch (Exception e) {
            return null;
        }
    }

    private boolean isSafeHttpUrl(String value) {
        try {
            validateExternalUrl(new URL(value));
            return true;
        } catch (Exception e) {
            return false;
        }
    }

    private boolean isDefaultFavicon(String faviconUrl) {
        return CommonConstant.DEFAULT_FAVICON.equals(faviconUrl);
    }

    private String fetchHtml(String pageUrl, long deadlineMs) throws IOException {
        HttpURLConnection connection = null;
        try {
            URL current = new URL(pageUrl);
            for (int i = 0; i <= maxRedirects; i++) {
                if (isTimedOut(deadlineMs)) {
                    return null;
                }
                validateExternalUrl(current);
                int timeout = cappedTimeoutMs(deadlineMs);
                connection = (HttpURLConnection) current.openConnection();
                connection.setInstanceFollowRedirects(false);
                connection.setConnectTimeout(timeout);
                connection.setReadTimeout(timeout);
                connection.setRequestMethod("GET");
                connection.setRequestProperty("User-Agent",
                        "Mozilla/5.0 (compatible; BookmarkManager/1.0; +https://localhost)");
                connection.setRequestProperty("Accept", "text/html,application/xhtml+xml;q=0.9,*/*;q=0.8");
                int code = connection.getResponseCode();
                if (code >= 300 && code < 400) {
                    String location = connection.getHeaderField("Location");
                    connection.disconnect();
                    if (!StringUtils.hasText(location)) {
                        return null;
                    }
                    current = new URL(current, location);
                    continue;
                }
                if (code != 200) {
                    return null;
                }
                String contentType = connection.getContentType();
                if (contentType != null) {
                    String lower = contentType.toLowerCase(Locale.ROOT);
                    if (!lower.contains("text/html")
                            && !lower.contains("application/xhtml")
                            && !lower.contains("text/plain")) {
                        return null;
                    }
                }
                Charset charset = StandardCharsets.UTF_8;
                if (contentType != null && contentType.toLowerCase(Locale.ROOT).contains("charset=")) {
                    try {
                        String name = contentType.substring(contentType.toLowerCase(Locale.ROOT).indexOf("charset=") + 8)
                                .split("[;\\s]")[0]
                                .replace("\"", "")
                                .trim();
                        if (StringUtils.hasText(name)) {
                            charset = Charset.forName(name);
                        }
                    } catch (Exception ignored) {
                        charset = StandardCharsets.UTF_8;
                    }
                }
                try (InputStream in = connection.getInputStream()) {
                    ByteArrayOutputStream out = new ByteArrayOutputStream();
                    byte[] buffer = new byte[8192];
                    int total = 0;
                    int read;
                    while ((read = in.read(buffer)) != -1) {
                        if (isTimedOut(deadlineMs)) {
                            return null;
                        }
                        total += read;
                        if (total > maxResponseBytes) {
                            break;
                        }
                        out.write(buffer, 0, read);
                    }
                    if (out.size() == 0) {
                        return null;
                    }
                    return new String(out.toByteArray(), charset);
                }
            }
            return null;
        } finally {
            if (connection != null) {
                connection.disconnect();
            }
        }
    }

    private void saveCache(String domain, String faviconUrl, int status, BookmarkIconCache existing) {
        if (existing == null) {
            BookmarkIconCache cache = new BookmarkIconCache();
            cache.setWebsiteDomain(domain);
            cache.setFaviconUrl(faviconUrl);
            cache.setFetchStatus(status);
            iconCacheMapper.insert(cache);
        } else {
            existing.setFaviconUrl(faviconUrl);
            existing.setFetchStatus(status);
            iconCacheMapper.update(existing);
        }
    }

    /**
     * 安全探测图标是否可访问：校验主机、限制重定向与响应大小，防止 SSRF。
     */
    private boolean isReachableImage(String imageUrl, long deadlineMs) {
        HttpURLConnection connection = null;
        try {
            URL current = new URL(imageUrl);
            for (int i = 0; i <= maxRedirects; i++) {
                if (isTimedOut(deadlineMs)) {
                    return false;
                }
                validateExternalUrl(current);
                int timeout = cappedTimeoutMs(deadlineMs);
                connection = (HttpURLConnection) current.openConnection();
                connection.setInstanceFollowRedirects(false);
                connection.setConnectTimeout(timeout);
                connection.setReadTimeout(timeout);
                connection.setRequestMethod("GET");
                connection.setRequestProperty("User-Agent", "BookmarkManager/1.0");
                int code = connection.getResponseCode();
                if (code >= 300 && code < 400) {
                    String location = connection.getHeaderField("Location");
                    connection.disconnect();
                    if (!StringUtils.hasText(location)) {
                        return false;
                    }
                    current = new URL(current, location);
                    continue;
                }
                if (code != 200) {
                    return false;
                }
                String contentType = connection.getContentType();
                if (contentType != null) {
                    String lower = contentType.toLowerCase(Locale.ROOT);
                    if (!lower.startsWith("image/")
                            && !lower.contains("icon")
                            && !lower.contains("octet-stream")
                            && !lower.contains("svg")) {
                        return false;
                    }
                }
                long contentLength = connection.getContentLengthLong();
                if (contentLength > maxResponseBytes) {
                    return false;
                }
                try (InputStream in = connection.getInputStream()) {
                    byte[] buffer = new byte[8192];
                    int total = 0;
                    int read;
                    while ((read = in.read(buffer)) != -1) {
                        if (isTimedOut(deadlineMs)) {
                            return false;
                        }
                        total += read;
                        if (total > maxResponseBytes) {
                            return false;
                        }
                    }
                    return total > 0;
                }
            }
            return false;
        } catch (Exception e) {
            return false;
        } finally {
            if (connection != null) {
                connection.disconnect();
            }
        }
    }

    private void validateExternalUrl(URL url) throws IOException {
        String protocol = url.getProtocol();
        if (!"http".equalsIgnoreCase(protocol) && !"https".equalsIgnoreCase(protocol)) {
            throw new IOException("invalid protocol");
        }
        String host = url.getHost();
        if (!StringUtils.hasText(host)) {
            throw new IOException("empty host");
        }
        UrlSecurityUtils.validateHost(host);
        try {
            InetAddress[] addresses = InetAddress.getAllByName(host);
            for (InetAddress address : addresses) {
                if (UrlSecurityUtils.isUnsafeAddress(address)) {
                    throw new IOException("unsafe address");
                }
            }
        } catch (UnknownHostException e) {
            throw new IOException("unknown host");
        }
    }
}
