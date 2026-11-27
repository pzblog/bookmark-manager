package com.bookmark.vo;

import lombok.Builder;
import lombok.Data;

import java.util.Date;

@Data
@Builder
public class WebsiteStatsVO {

    private Long totalCount;
    private Date lastUpdatedAt;
}
