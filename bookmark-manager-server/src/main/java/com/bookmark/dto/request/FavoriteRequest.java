package com.bookmark.dto.request;

import lombok.Data;

import javax.validation.constraints.NotNull;

@Data
public class FavoriteRequest {

    @NotNull(message = "收藏状态不能为空")
    private Boolean favorite;
}
