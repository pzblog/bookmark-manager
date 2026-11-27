package com.bookmark.vo;

import lombok.Builder;
import lombok.Data;

import java.util.List;

@Data
@Builder
public class ImportPreviewVO {

    private String importToken;
    private String fileName;
    private int totalCount;
    private int folderCount;
    private int importableCount;
    private int duplicateCount;
    private int invalidCount;
    private int newCount;
    private List<ImportItemVO> items;

    @Data
    @Builder
    public static class ImportItemVO {
        private String websiteName;
        private String websiteUrl;
        private String categoryName;
        private boolean duplicate;
        private boolean invalid;
    }
}
