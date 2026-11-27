package com.bookmark;

import com.bookmark.common.constant.CommonConstant;
import com.bookmark.common.utils.FaviconUtils;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class FaviconUtilsTest {

    @Test
    void rejectDataImageBase64() {
        String icon = "data:image/png;base64,iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAYAAAAfFcSJAAAADUlEQVR42mP8z8BQDwAEhQGAhKmMIQAAAABJRU5ErkJggg==";
        assertNull(FaviconUtils.normalize(icon));
        assertEquals(CommonConstant.DEFAULT_FAVICON, FaviconUtils.sanitize(icon));
        assertFalse(FaviconUtils.isUsable(icon));
    }

    @Test
    void acceptHttpIcon() {
        String icon = "https://example.com/favicon.ico";
        assertEquals(icon, FaviconUtils.normalize(icon));
        assertTrue(FaviconUtils.isUsable(icon));
        assertNotNull(FaviconUtils.sanitize(icon));
    }

    @Test
    void defaultNotUsable() {
        assertFalse(FaviconUtils.isUsable(CommonConstant.DEFAULT_FAVICON));
    }
}
