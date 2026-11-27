package com.bookmark.dto.request;

import lombok.Data;

import javax.validation.constraints.NotBlank;
import javax.validation.constraints.Size;

@Data
public class CategoryRequest {

    @NotBlank(message = "分类名称不能为空")
    @Size(max = 64, message = "分类名称不能超过64个字符")
    private String categoryName;

    @Size(max = 256, message = "分类图标地址过长")
    private String categoryIcon;

    /** 父分类 ID，0 或 null 表示一级分类 */
    private Long parentId;
}
