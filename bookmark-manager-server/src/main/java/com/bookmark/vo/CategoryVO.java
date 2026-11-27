package com.bookmark.vo;

import lombok.Builder;
import lombok.Data;

import java.util.Date;

@Data
@Builder
public class CategoryVO {

    private Long id;
    private Long parentId;
    private String categoryName;
    private String categoryIcon;
    private Integer sortOrder;
    private Integer isFavorite;
    private Integer favoriteSort;
    private Date createTime;
    private Date updateTime;
}
