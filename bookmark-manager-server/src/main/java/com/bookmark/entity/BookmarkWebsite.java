package com.bookmark.entity;

import lombok.Data;

import java.util.Date;

@Data
public class BookmarkWebsite {

    private Long id;
    private Long userId;
    private Long categoryId;
    private String websiteName;
    private String websiteUrl;
    private String websiteDomain;
    private String faviconUrl;
    private String description;
    private Integer isPinned;
    private Integer sortOrder;
    private Date createTime;
    private Date updateTime;
    private Integer deleted;

    /** 仅用于更新时清空分类，不落库 */
    private Boolean clearCategory;
}
