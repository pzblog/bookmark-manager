package com.bookmark.dto.request;

import lombok.Data;

import javax.validation.constraints.NotBlank;
import javax.validation.constraints.Size;

@Data
public class WebsiteRequest {

    @NotBlank(message = "网站名称不能为空")
    @Size(max = 128, message = "网站名称不能超过128个字符")
    private String websiteName;

    @NotBlank(message = "网站地址不能为空")
    @Size(max = 1024, message = "网站地址不能超过1024个字符")
    private String websiteUrl;

    private Long categoryId;

    @Size(max = 512, message = "描述不能超过512个字符")
    private String description;

    @Size(max = 1024, message = "图标地址过长")
    private String faviconUrl;
}
