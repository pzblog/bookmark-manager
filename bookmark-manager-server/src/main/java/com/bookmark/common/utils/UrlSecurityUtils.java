package com.bookmark.common.utils;

import com.bookmark.common.exception.BusinessException;
import com.bookmark.common.result.ResultCode;

import java.net.IDN;
import java.net.InetAddress;
import java.net.URI;
import java.net.UnknownHostException;
import java.util.Locale;
import java.util.regex.Pattern;

/**
 * URL 安全校验工具。
 * <p>
 * 收藏入库只校验协议/格式，允许内网地址；服务端主动访问（抓图标）才做 SSRF 防护。
 */
public final class UrlSecurityUtils {

    private static final Pattern IPV4_PATTERN = Pattern.compile(
            "^((25[0-5]|2[0-4]\\d|[01]?\\d\\d?)\\.){3}(25[0-5]|2[0-4]\\d|[01]?\\d\\d?)$");

    private UrlSecurityUtils() {
    }

    /** 默认按「服务端拉取」严格校验（防 SSRF）。 */
    public static URI validateAndParseHttpUrl(String rawUrl) {
        return validateAndParseHttpUrl(rawUrl, true);
    }

    /**
     * @param forServerFetch true=服务端将访问该地址，禁止内网/保留地址；false=仅入库/展示，允许内网
     */
    public static URI validateAndParseHttpUrl(String rawUrl, boolean forServerFetch) {
        if (rawUrl == null || rawUrl.trim().isEmpty()) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "网址不能为空");
        }
        String url = rawUrl.trim();
        if (url.length() > 1024) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "网址过长");
        }
        URI uri;
        try {
            uri = new URI(url);
        } catch (Exception e) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "网址格式不正确");
        }
        String scheme = uri.getScheme();
        if (scheme == null || (!"http".equalsIgnoreCase(scheme) && !"https".equalsIgnoreCase(scheme))) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "仅支持 HTTP/HTTPS 协议");
        }
        String host = uri.getHost();
        if (host == null || host.trim().isEmpty()) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "网址缺少有效域名");
        }
        validateHost(host, forServerFetch);
        return uri;
    }

    public static String extractDomain(String rawUrl) {
        return extractDomain(rawUrl, true);
    }

    public static String extractDomain(String rawUrl, boolean forServerFetch) {
        URI uri = validateAndParseHttpUrl(rawUrl, forServerFetch);
        String host = uri.getHost().toLowerCase(Locale.ROOT);
        if (host.endsWith(".")) {
            host = host.substring(0, host.length() - 1);
        }
        try {
            return IDN.toASCII(host);
        } catch (Exception e) {
            return host;
        }
    }

    public static void validateHost(String host) {
        validateHost(host, true);
    }

    public static void validateHost(String host, boolean forServerFetch) {
        String normalized = host.toLowerCase(Locale.ROOT).trim();
        if (normalized.endsWith(".")) {
            normalized = normalized.substring(0, normalized.length() - 1);
        }
        if (normalized.isEmpty()) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "网址缺少有效域名");
        }

        // 入库场景：只做基本主机格式校验，允许内网 / localhost
        if (!forServerFetch) {
            if (normalized.contains(":") || normalized.startsWith("[")) {
                // 裸 IPv6 字面量暂不支持；带方括号的应已由 URI 解析为 host
                throw new BusinessException(ResultCode.BAD_REQUEST, "不支持的主机格式");
            }
            return;
        }

        if ("localhost".equals(normalized) || normalized.endsWith(".localhost")
                || "metadata.google.internal".equals(normalized)
                || normalized.endsWith(".internal")
                || normalized.endsWith(".local")) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "不允许访问本地或内网地址");
        }

        if (IPV4_PATTERN.matcher(normalized).matches()) {
            if (isPrivateOrReservedIp(normalized)) {
                throw new BusinessException(ResultCode.BAD_REQUEST, "不允许访问内网或保留 IP 地址");
            }
            return;
        }

        if (normalized.contains(":") || normalized.startsWith("[")) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "不支持的主机格式");
        }

        // 对域名再做一次解析校验（防止解析到内网）
        try {
            InetAddress[] addresses = InetAddress.getAllByName(normalized);
            for (InetAddress address : addresses) {
                if (isUnsafeAddress(address)) {
                    throw new BusinessException(ResultCode.BAD_REQUEST, "不允许访问内网或保留地址");
                }
            }
        } catch (UnknownHostException e) {
            // 域名解析失败时允许继续
        }
    }

    /** 主机是否允许被服务端主动访问（抓图标等）。 */
    public static boolean isSafeForServerFetch(String host) {
        try {
            validateHost(host, true);
            return true;
        } catch (BusinessException e) {
            return false;
        }
    }

    public static boolean isUnsafeAddress(InetAddress address) {
        return address.isAnyLocalAddress()
                || address.isLoopbackAddress()
                || address.isLinkLocalAddress()
                || address.isSiteLocalAddress()
                || address.isMulticastAddress()
                || isPrivateOrReservedIp(address.getHostAddress());
    }

    public static boolean isPrivateOrReservedIp(String ip) {
        if (ip == null) {
            return true;
        }
        String value = ip.toLowerCase(Locale.ROOT);
        if (value.startsWith("127.") || value.startsWith("10.")
                || value.startsWith("192.168.") || value.startsWith("169.254.")
                || value.equals("0.0.0.0") || value.equals("255.255.255.255")) {
            return true;
        }
        // 172.16.0.0 – 172.31.255.255
        if (value.startsWith("172.")) {
            String[] parts = value.split("\\.");
            if (parts.length == 4) {
                try {
                    int second = Integer.parseInt(parts[1]);
                    if (second >= 16 && second <= 31) {
                        return true;
                    }
                } catch (NumberFormatException ignored) {
                    return true;
                }
            }
        }
        // IPv6 localhost / unique local / link-local
        if ("::1".equals(value) || value.startsWith("fc") || value.startsWith("fd")
                || value.startsWith("fe80") || value.startsWith("::ffff:127.")
                || value.startsWith("::ffff:10.") || value.startsWith("::ffff:192.168.")) {
            return true;
        }
        // AWS/GCP metadata
        return "169.254.169.254".equals(value);
    }

    public static String normalizeUrl(String rawUrl) {
        return normalizeUrl(rawUrl, true);
    }

    public static String normalizeUrl(String rawUrl, boolean forServerFetch) {
        URI uri = validateAndParseHttpUrl(rawUrl, forServerFetch);
        StringBuilder sb = new StringBuilder();
        sb.append(uri.getScheme().toLowerCase(Locale.ROOT)).append("://").append(uri.getHost().toLowerCase(Locale.ROOT));
        if (uri.getPort() > 0 && uri.getPort() != 80 && uri.getPort() != 443) {
            sb.append(":").append(uri.getPort());
        }
        String path = uri.getRawPath();
        if (path == null || path.isEmpty()) {
            sb.append("/");
        } else {
            sb.append(path);
        }
        if (uri.getRawQuery() != null) {
            sb.append("?").append(uri.getRawQuery());
        }
        return sb.toString();
    }
}
