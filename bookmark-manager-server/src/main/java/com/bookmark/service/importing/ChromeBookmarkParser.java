package com.bookmark.service.importing;

import com.bookmark.common.exception.BusinessException;
import com.bookmark.common.utils.UrlSecurityUtils;
import org.jsoup.Jsoup;
import org.jsoup.nodes.Document;
import org.jsoup.nodes.Element;
import org.jsoup.parser.Parser;
import org.springframework.util.StringUtils;

import java.io.InputStream;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * 解析 Chrome / Netscape Bookmark File Format。
 * Chrome 导出结构中，文件夹的嵌套 &lt;DL&gt; 通常是 &lt;DT&gt; 的兄弟节点，而不是子节点。
 */
public final class ChromeBookmarkParser {

    private static final Set<String> SYSTEM_ROOT_FOLDERS = new HashSet<String>(Arrays.asList(
            "bookmarks",
            "bookmarks bar",
            "bookmarkers bar",
            "bookmark bar",
            "书签栏",
            "书签",
            "其他书签",
            "other bookmarks",
            "移动设备书签",
            "mobile bookmarks",
            "已导入的书签",
            "imported"
    ));

    private ChromeBookmarkParser() {
    }

    public static ParseResult parse(byte[] bytes, String filenameHint) {
        if (bytes == null || bytes.length == 0) {
            throw new BusinessException("文件内容为空");
        }
        String raw = decodeHtml(bytes);
        if (!looksLikeNetscapeBookmark(raw)) {
            throw new BusinessException("不是有效的 Chrome 书签 HTML 文件");
        }
        Document doc = Jsoup.parse(raw, "", Parser.htmlParser());
        Element rootDl = findRootDl(doc);
        if (rootDl == null) {
            throw new BusinessException("无法识别书签文件格式");
        }

        List<ParsedItem> valid = new ArrayList<>();
        List<ParsedItem> invalid = new ArrayList<>();
        Set<String> folders = new HashSet<>();
        walk(rootDl, Collections.<String>emptyList(), valid, invalid, folders);

        ParseResult result = new ParseResult();
        result.filename = filenameHint;
        result.validItems = valid;
        result.invalidCount = invalid.size();
        result.folderCount = folders.size();
        return result;
    }

    public static ParseResult parse(InputStream in, String filenameHint) throws Exception {
        byte[] bytes = readAll(in);
        return parse(bytes, filenameHint);
    }

    private static Element findRootDl(Document doc) {
        Element body = doc.body();
        if (body != null) {
            for (Element child : body.children()) {
                if ("dl".equalsIgnoreCase(child.tagName())) {
                    return child;
                }
            }
            Element first = body.selectFirst("dl");
            if (first != null) {
                return first;
            }
        }
        return doc.selectFirst("dl");
    }

    private static void walk(Element dl,
                             List<String> path,
                             List<ParsedItem> valid,
                             List<ParsedItem> invalid,
                             Set<String> folders) {
        if (dl == null) {
            return;
        }
        List<Element> children = dl.children();
        for (int i = 0; i < children.size(); i++) {
            Element child = children.get(i);
            if (!"dt".equalsIgnoreCase(child.tagName())) {
                continue;
            }
            Element h3 = firstChildTag(child, "h3");
            Element a = firstChildTag(child, "a");
            if (h3 != null) {
                String folderName = decodeText(h3.text());
                Element nested = findNestedDl(child, i < children.size() - 1 ? children.get(i + 1) : null,
                        child.nextElementSibling());
                List<String> nextPath = appendFolder(path, folderName);
                if (!nextPath.isEmpty()) {
                    folders.add(joinPath(nextPath));
                }
                walk(nested, nextPath, valid, invalid, folders);
            } else if (a != null) {
                ParsedItem item = toItem(a, path);
                if (item.valid) {
                    valid.add(item);
                } else {
                    invalid.add(item);
                }
            }
        }
    }

    private static Element findNestedDl(Element dt, Element nextChild, Element nextSibling) {
        Element nested = firstChildTag(dt, "dl");
        if (nested != null) {
            return nested;
        }
        if (nextSibling != null && "dl".equalsIgnoreCase(nextSibling.tagName())) {
            return nextSibling;
        }
        if (nextSibling != null && "dd".equalsIgnoreCase(nextSibling.tagName())) {
            Element inDd = firstChildTag(nextSibling, "dl");
            if (inDd != null) {
                return inDd;
            }
        }
        if (nextChild != null && "dl".equalsIgnoreCase(nextChild.tagName())) {
            return nextChild;
        }
        return null;
    }

    private static Element firstChildTag(Element parent, String tag) {
        for (Element child : parent.children()) {
            if (tag.equalsIgnoreCase(child.tagName())) {
                return child;
            }
        }
        return null;
    }

    private static List<String> appendFolder(List<String> path, String folderName) {
        if (!StringUtils.hasText(folderName)) {
            return path;
        }
        String normalized = folderName.trim();
        if (isSystemRootFolder(normalized)) {
            return path;
        }
        List<String> next = new ArrayList<>(path);
        next.add(normalized);
        return next;
    }

    private static boolean isSystemRootFolder(String name) {
        return SYSTEM_ROOT_FOLDERS.contains(name.toLowerCase(Locale.ROOT));
    }

    private static String joinPath(List<String> path) {
        if (path == null || path.isEmpty()) {
            return null;
        }
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < path.size(); i++) {
            if (i > 0) {
                sb.append('/');
            }
            sb.append(path.get(i));
        }
        return sb.toString();
    }

    private static ParsedItem toItem(Element a, List<String> path) {
        ParsedItem item = new ParsedItem();
        item.name = decodeText(a.text());
        String href = a.attr("href");
        item.rawUrl = href;
        // Chrome/Edge 导出的 ICON 多为超长 base64，导入不落库；仅保留短 http(s)
        item.icon = extractUsableIcon(a);
        item.addDate = a.attr("ADD_DATE");
        item.categoryName = joinPath(path);

        if (!StringUtils.hasText(item.name) || !StringUtils.hasText(href)) {
            item.valid = false;
            item.invalidReason = "缺少名称或网址";
            return item;
        }
        try {
            // 批量导入跳过逐条 DNS，避免上千次解析导致超时
            item.url = UrlSecurityUtils.normalizeUrl(href.trim(), false);
            item.domain = UrlSecurityUtils.extractDomain(item.url, false);
            item.valid = true;
        } catch (Exception e) {
            item.valid = false;
            item.invalidReason = e.getMessage() == null ? "无效网址" : e.getMessage();
        }
        return item;
    }

    private static String extractUsableIcon(Element a) {
        String icon = a.hasAttr("ICON") ? a.attr("ICON") : a.attr("icon");
        if (!StringUtils.hasText(icon)) {
            return null;
        }
        String value = icon.trim();
        if (value.length() > 1024) {
            return null;
        }
        String lower = value.toLowerCase(Locale.ROOT);
        if (lower.startsWith("http://") || lower.startsWith("https://")) {
            return value;
        }
        return null;
    }

    private static String decodeText(String text) {
        if (text == null) {
            return "";
        }
        return Parser.unescapeEntities(text, false).trim();
    }

    private static boolean looksLikeNetscapeBookmark(String raw) {
        String lower = raw.toLowerCase(Locale.ROOT);
        return lower.contains("netscape-bookmark-file")
                || (lower.contains("<dl") && lower.contains("<dt") && lower.contains("<a "))
                || (lower.contains("<dl") && lower.contains("<h3") && lower.contains("href="));
    }

    private static String decodeHtml(byte[] bytes) {
        // 优先 UTF-8；若明显乱码且含 charset=gbk 再回退
        String utf8 = new String(bytes, StandardCharsets.UTF_8);
        String lowerHead = utf8.length() > 500 ? utf8.substring(0, 500).toLowerCase(Locale.ROOT) : utf8.toLowerCase(Locale.ROOT);
        if (lowerHead.contains("charset=gbk") || lowerHead.contains("charset=gb2312")) {
            return new String(bytes, Charset.forName("GBK"));
        }
        return utf8;
    }

    private static byte[] readAll(InputStream in) throws Exception {
        byte[] buffer = new byte[8192];
        int n;
        java.io.ByteArrayOutputStream out = new java.io.ByteArrayOutputStream();
        while ((n = in.read(buffer)) != -1) {
            out.write(buffer, 0, n);
        }
        return out.toByteArray();
    }

    public static class ParseResult {
        private String filename;
        private List<ParsedItem> validItems = new ArrayList<>();
        private int invalidCount;
        private int folderCount;

        public String getFilename() {
            return filename;
        }

        public List<ParsedItem> getValidItems() {
            return validItems;
        }

        public int getInvalidCount() {
            return invalidCount;
        }

        public int getFolderCount() {
            return folderCount;
        }

        public int getTotalDiscovered() {
            return validItems.size() + invalidCount;
        }
    }

    public static class ParsedItem {
        private String name;
        private String url;
        private String rawUrl;
        private String domain;
        private String categoryName;
        private String icon;
        private String addDate;
        private boolean valid;
        private String invalidReason;

        public String getName() {
            return name;
        }

        public String getUrl() {
            return url;
        }

        public String getDomain() {
            return domain;
        }

        public String getCategoryName() {
            return categoryName;
        }

        public String getIcon() {
            return icon;
        }

        public boolean isValid() {
            return valid;
        }
    }
}
