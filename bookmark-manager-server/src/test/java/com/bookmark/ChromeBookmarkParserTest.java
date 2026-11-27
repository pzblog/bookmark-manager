package com.bookmark;

import com.bookmark.common.exception.BusinessException;
import com.bookmark.service.importing.ChromeBookmarkParser;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ChromeBookmarkParserTest {

    @Test
    void parseSingleBookmark() {
        String html = chromeDoc(
                "<DT><H3>书签栏</H3>\n"
                        + "<DL><p>\n"
                        + "    <DT><A HREF=\"https://github.com/\">GitHub</A>\n"
                        + "</DL><p>\n"
        );
        ChromeBookmarkParser.ParseResult result = ChromeBookmarkParser.parse(html.getBytes(StandardCharsets.UTF_8), "bookmarks.html");
        assertEquals(1, result.getValidItems().size());
        assertEquals("GitHub", result.getValidItems().get(0).getName());
        assertEquals("https://github.com/", result.getValidItems().get(0).getUrl());
        // 书签栏下直接网址 -> 未分类
        assertTrue(result.getValidItems().get(0).getCategoryName() == null);
    }

    @Test
    void parseChineseAndNestedFolders() {
        String html = chromeDoc(
                "<DT><H3>书签栏</H3>\n"
                        + "<DL><p>\n"
                        + "    <DT><H3>工作</H3>\n"
                        + "    <DL><p>\n"
                        + "        <DT><H3>邮箱</H3>\n"
                        + "        <DL><p>\n"
                        + "            <DT><A HREF=\"https://mail.google.com/\">Gmail 邮箱</A>\n"
                        + "        </DL><p>\n"
                        + "        <DT><H3>开发</H3>\n"
                        + "        <DL><p>\n"
                        + "            <DT><A HREF=\"https://github.com/explore\">GitHub Explore</A>\n"
                        + "            <DT><A HREF=\"https://stackoverflow.com/\">Stack Overflow</A>\n"
                        + "        </DL><p>\n"
                        + "    </DL><p>\n"
                        + "    <DT><H3>AI 工具</H3>\n"
                        + "    <DL><p>\n"
                        + "        <DT><A HREF=\"https://chatgpt.com/\">ChatGPT</A>\n"
                        + "    </DL><p>\n"
                        + "</DL><p>\n"
                        + "<DT><H3>其他书签</H3>\n"
                        + "<DL><p>\n"
                        + "    <DT><A HREF=\"https://example.com/life\">生活直达</A>\n"
                        + "</DL><p>\n"
        );
        ChromeBookmarkParser.ParseResult result = ChromeBookmarkParser.parse(html.getBytes(StandardCharsets.UTF_8), "bookmarks_2026_11_12.html");
        assertEquals(5, result.getValidItems().size());
        assertTrue(result.getFolderCount() >= 3);

        List<String> categories = result.getValidItems().stream()
                .map(ChromeBookmarkParser.ParsedItem::getCategoryName)
                .collect(Collectors.toList());
        assertTrue(categories.contains("工作/邮箱"));
        assertTrue(categories.contains("工作/开发"));
        assertTrue(categories.contains("AI 工具"));
        assertTrue(categories.contains(null));
    }

    @Test
    void parseSameNameFoldersUnderDifferentParents() {
        String html = chromeDoc(
                "<DT><H3>书签栏</H3>\n"
                        + "<DL><p>\n"
                        + "    <DT><H3>工作</H3>\n"
                        + "    <DL><p>\n"
                        + "        <DT><H3>工具</H3>\n"
                        + "        <DL><p>\n"
                        + "            <DT><A HREF=\"https://a.example.com/\">A</A>\n"
                        + "        </DL><p>\n"
                        + "    </DL><p>\n"
                        + "    <DT><H3>生活</H3>\n"
                        + "    <DL><p>\n"
                        + "        <DT><H3>工具</H3>\n"
                        + "        <DL><p>\n"
                        + "            <DT><A HREF=\"https://b.example.com/\">B</A>\n"
                        + "        </DL><p>\n"
                        + "    </DL><p>\n"
                        + "</DL><p>\n"
        );
        ChromeBookmarkParser.ParseResult result = ChromeBookmarkParser.parse(html.getBytes(StandardCharsets.UTF_8), "x.html");
        assertEquals(2, result.getValidItems().size());
        List<String> cats = result.getValidItems().stream()
                .map(ChromeBookmarkParser.ParsedItem::getCategoryName)
                .collect(Collectors.toList());
        assertTrue(cats.contains("工作/工具"));
        assertTrue(cats.contains("生活/工具"));
    }

    @Test
    void parseInvalidAndSpecialChars() {
        String html = chromeDoc(
                "<DT><H3>书签栏</H3>\n"
                        + "<DL><p>\n"
                        + "    <DT><A HREF=\"javascript:alert(1)\">坏链接</A>\n"
                        + "    <DT><A HREF=\"http://127.0.0.1/admin\">内网</A>\n"
                        + "    <DT><A HREF=\"https://example.com/a&amp;b=1\">特殊 &amp; 字符</A>\n"
                        + "    <DT><H3>空文件夹</H3>\n"
                        + "    <DL><p>\n"
                        + "    </DL><p>\n"
                        + "</DL><p>\n"
        );
        ChromeBookmarkParser.ParseResult result = ChromeBookmarkParser.parse(html.getBytes(StandardCharsets.UTF_8), "x.html");
        assertEquals(1, result.getValidItems().size());
        assertTrue(result.getInvalidCount() >= 2);
        assertEquals("特殊 & 字符", result.getValidItems().get(0).getName());
        assertTrue(result.getValidItems().get(0).getUrl().contains("a&b=1")
                || result.getValidItems().get(0).getUrl().contains("a&amp;b=1")
                || result.getValidItems().get(0).getUrl().contains("example.com"));
    }

    @Test
    void parseWithIconAttribute() {
        String html = chromeDoc(
                "<DT><A HREF=\"https://example.com/\" ICON=\"https://example.com/favicon.ico\">Example</A>\n"
        );
        ChromeBookmarkParser.ParseResult result = ChromeBookmarkParser.parse(html.getBytes(StandardCharsets.UTF_8), "x.htm");
        assertEquals(1, result.getValidItems().size());
        assertEquals("https://example.com/favicon.ico", result.getValidItems().get(0).getIcon());
    }

    @Test
    void parseWithBase64IconAttributeIgnored() {
        String icon = "data:image/png;base64,iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAYAAAAfFcSJAAAADUlEQVR42mP8z8BQDwAEhQGAhKmMIQAAAABJRU5ErkJggg==";
        String html = chromeDoc(
                "<DT><A HREF=\"https://example.com/\" ICON=\"" + icon + "\">Example</A>\n"
        );
        ChromeBookmarkParser.ParseResult result = ChromeBookmarkParser.parse(html.getBytes(StandardCharsets.UTF_8), "x.htm");
        assertEquals(1, result.getValidItems().size());
        // base64 ICON 不入库，解析阶段直接丢弃以加速大文件导入
        assertEquals(null, result.getValidItems().get(0).getIcon());
    }

    @Test
    void rejectEmptyAndNonChrome() {
        assertThrows(BusinessException.class,
                () -> ChromeBookmarkParser.parse(new byte[0], "empty.html"));
        assertThrows(BusinessException.class,
                () -> ChromeBookmarkParser.parse("<html><body>hello</body></html>".getBytes(StandardCharsets.UTF_8), "x.html"));
    }

    @Test
    void acceptEnglishBookmarksBarRoot() {
        String html = "<!DOCTYPE NETSCAPE-Bookmark-file-1>\n"
                + "<META HTTP-EQUIV=\"Content-Type\" CONTENT=\"text/html; charset=UTF-8\">\n"
                + "<TITLE>Bookmarks</TITLE>\n"
                + "<H1>Bookmarks</H1>\n"
                + "<DL><p>\n"
                + "    <DT><H3>Bookmarks bar</H3>\n"
                + "    <DL><p>\n"
                + "        <DT><H3>Dev</H3>\n"
                + "        <DL><p>\n"
                + "            <DT><A HREF=\"https://npmjs.com/\">npm</A>\n"
                + "        </DL><p>\n"
                + "    </DL><p>\n"
                + "</DL><p>\n";
        ChromeBookmarkParser.ParseResult result = ChromeBookmarkParser.parse(html.getBytes(StandardCharsets.UTF_8), "bookmarks.htm");
        assertEquals(1, result.getValidItems().size());
        assertEquals("Dev", result.getValidItems().get(0).getCategoryName());
        assertFalse("Bookmarks bar".equals(result.getValidItems().get(0).getCategoryName()));
    }

    private String chromeDoc(String bodyInner) {
        return "<!DOCTYPE NETSCAPE-Bookmark-file-1>\n"
                + "<!-- This is an automatically generated file.\n"
                + "     It will be read and overwritten.\n"
                + "     DO NOT EDIT! -->\n"
                + "<META HTTP-EQUIV=\"Content-Type\" CONTENT=\"text/html; charset=UTF-8\">\n"
                + "<TITLE>Bookmarks</TITLE>\n"
                + "<H1>Bookmarks</H1>\n"
                + "<DL><p>\n"
                + bodyInner
                + "</DL><p>\n";
    }
}
