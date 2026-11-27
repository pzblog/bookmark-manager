package com.bookmark.dto.request;

import lombok.Data;

import javax.validation.constraints.NotNull;

@Data
public class PinRequest {

    @NotNull(message = "置顶状态不能为空")
    private Boolean pinned;
}
