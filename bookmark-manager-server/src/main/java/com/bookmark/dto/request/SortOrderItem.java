package com.bookmark.dto.request;

import lombok.Data;

import javax.validation.constraints.NotNull;

@Data
public class SortOrderItem {

    @NotNull(message = "ID 不能为空")
    private Long id;

    @NotNull(message = "排序值不能为空")
    private Integer sortOrder;
}
