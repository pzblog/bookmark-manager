package com.bookmark.service;

import com.bookmark.common.result.PageResult;
import com.bookmark.dto.request.SortRequest;
import com.bookmark.dto.request.WebsiteRequest;
import com.bookmark.vo.WebsiteStatsVO;
import com.bookmark.vo.WebsiteVO;

public interface WebsiteService {

    PageResult<WebsiteVO> list(Long categoryId, Boolean uncategorized, String keyword, int pageNum, int pageSize);

    WebsiteVO getById(Long id);

    WebsiteVO create(WebsiteRequest request);

    WebsiteVO update(Long id, WebsiteRequest request);

    void delete(Long id);

    WebsiteVO pin(Long id, boolean pinned);

    void sort(SortRequest request);

    PageResult<WebsiteVO> search(String keyword, int pageNum, int pageSize);

    WebsiteStatsVO stats();
}
