package com.bookmark.controller;

import com.bookmark.common.result.PageResult;
import com.bookmark.common.result.Result;
import com.bookmark.dto.request.PinRequest;
import com.bookmark.dto.request.SortRequest;
import com.bookmark.dto.request.WebsiteRequest;
import com.bookmark.service.WebsiteService;
import com.bookmark.vo.WebsiteStatsVO;
import com.bookmark.vo.WebsiteVO;
import lombok.RequiredArgsConstructor;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/websites")
@RequiredArgsConstructor
public class WebsiteController {

    private final WebsiteService websiteService;

    @GetMapping
    public Result<PageResult<WebsiteVO>> list(
            @RequestParam(required = false) Long categoryId,
            @RequestParam(required = false) Boolean uncategorized,
            @RequestParam(required = false) String keyword,
            @RequestParam(defaultValue = "1") int pageNum,
            @RequestParam(defaultValue = "30") int pageSize) {
        return Result.success(websiteService.list(categoryId, uncategorized, keyword, pageNum, pageSize));
    }

    @GetMapping("/search")
    public Result<PageResult<WebsiteVO>> search(
            @RequestParam String keyword,
            @RequestParam(defaultValue = "1") int pageNum,
            @RequestParam(defaultValue = "30") int pageSize) {
        return Result.success(websiteService.search(keyword, pageNum, pageSize));
    }

    @GetMapping("/stats")
    public Result<WebsiteStatsVO> stats() {
        return Result.success(websiteService.stats());
    }

    @GetMapping("/{id}")
    public Result<WebsiteVO> detail(@PathVariable Long id) {
        return Result.success(websiteService.getById(id));
    }

    @PostMapping
    public Result<WebsiteVO> create(@Validated @RequestBody WebsiteRequest request) {
        return Result.success(websiteService.create(request));
    }

    @PutMapping("/{id}")
    public Result<WebsiteVO> update(@PathVariable Long id, @Validated @RequestBody WebsiteRequest request) {
        return Result.success(websiteService.update(id, request));
    }

    @DeleteMapping("/{id}")
    public Result<Void> delete(@PathVariable Long id) {
        websiteService.delete(id);
        return Result.success();
    }

    @PutMapping("/{id}/pin")
    public Result<WebsiteVO> pin(@PathVariable Long id, @Validated @RequestBody PinRequest request) {
        return Result.success(websiteService.pin(id, Boolean.TRUE.equals(request.getPinned())));
    }

    @PutMapping("/sort")
    public Result<Void> sort(@Validated @RequestBody SortRequest request) {
        websiteService.sort(request);
        return Result.success();
    }
}
