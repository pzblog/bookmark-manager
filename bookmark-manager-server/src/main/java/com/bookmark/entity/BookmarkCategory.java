package com.bookmark.entity;

import lombok.Data;

import java.util.Date;

@Data
public class BookmarkCategory {

    private Long id;
    private Long userId;
    private Long parentId;
    private String categoryName;
    private String categoryIcon;
    private Integer sortOrder;
    /** 是否首页常用：1=是 0=否（仅一级分类） */
    private Integer isFavorite;
    /** 常用排序，越小越靠前 */
    private Integer favoriteSort;
    private Date createTime;
    private Date updateTime;
    private Integer deleted;
}
