package com.bookmark.dto.request;

import lombok.Data;

import javax.validation.Valid;
import java.util.List;

@Data
public class SortRequest {

    /** 按列表顺序重写为 0..n-1（分类排序、全量排序） */
    private List<Long> ids;

    /** 局部排序：只更新指定 id 的 sortOrder（网站组内拖拽） */
    @Valid
    private List<SortOrderItem> items;
}
