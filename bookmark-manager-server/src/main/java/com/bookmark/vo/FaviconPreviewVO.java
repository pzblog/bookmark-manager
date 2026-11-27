package com.bookmark.vo;

import lombok.Builder;
import lombok.Data;

@Data
@Builder
public class FaviconPreviewVO {

    private String websiteUrl;
    private String websiteDomain;
    private String faviconUrl;
    private boolean fromCache;
}
