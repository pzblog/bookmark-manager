package com.bookmark.vo;

import lombok.Builder;
import lombok.Data;

import java.util.Date;

@Data
@Builder
public class WebsiteVO {

    private Long id;
    private Long categoryId;
    private Long parentCategoryId;
    private String categoryName;
    private String parentCategoryName;
    /** 展示路径，例如：工作办公 / 邮箱 */
    private String categoryPath;
    private String websiteName;
    private String websiteUrl;
    private String websiteDomain;
    private String faviconUrl;
    private String description;
    private Integer isPinned;
    private Integer sortOrder;
    private Date createTime;
    private Date updateTime;
}
