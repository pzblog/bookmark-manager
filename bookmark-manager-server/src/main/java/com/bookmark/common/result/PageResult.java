package com.bookmark.common.result;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.Collections;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class PageResult<T> {

    private long total;
    private int pageNum;
    private int pageSize;
    private List<T> list;

    public static <T> PageResult<T> empty(int pageNum, int pageSize) {
        return PageResult.<T>builder()
                .total(0)
                .pageNum(pageNum)
                .pageSize(pageSize)
                .list(Collections.emptyList())
                .build();
    }
}
