package com.bookmark.vo;

import lombok.Builder;
import lombok.Data;

@Data
@Builder
public class ImportBatchItemVO {

    private String websiteName;
    private String websiteUrl;
    private String categoryName;
    /** success / duplicate / failed */
    private String status;
    private String message;
}
