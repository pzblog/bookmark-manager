package com.bookmark.entity;

import lombok.Data;

import java.util.Date;

@Data
public class BookmarkIconCache {

    private Long id;
    private String websiteDomain;
    private String faviconUrl;
    private Integer fetchStatus;
    private Date updateTime;
}
