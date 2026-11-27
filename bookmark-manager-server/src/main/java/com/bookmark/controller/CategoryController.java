package com.bookmark.controller;

import com.bookmark.common.result.Result;
import com.bookmark.dto.request.CategoryRequest;
import com.bookmark.dto.request.FavoriteRequest;
import com.bookmark.dto.request.SortRequest;
import com.bookmark.service.CategoryService;
import com.bookmark.vo.CategoryVO;
import lombok.RequiredArgsConstructor;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/categories")
@RequiredArgsConstructor
public class CategoryController {

    private final CategoryService categoryService;

    @GetMapping
    public Result<List<CategoryVO>> list() {
        return Result.success(categoryService.list());
    }

    @PostMapping
    public Result<CategoryVO> create(@Validated @RequestBody CategoryRequest request) {
        return Result.success(categoryService.create(request));
    }

    @PutMapping("/{id}")
    public Result<CategoryVO> update(@PathVariable Long id, @Validated @RequestBody CategoryRequest request) {
        return Result.success(categoryService.update(id, request));
    }

    @DeleteMapping("/{id}")
    public Result<Void> delete(@PathVariable Long id) {
        categoryService.delete(id);
        return Result.success();
    }

    @PutMapping("/sort")
    public Result<Void> sort(@Validated @RequestBody SortRequest request) {
        categoryService.sort(request);
        return Result.success();
    }

    @PutMapping("/favorites/sort")
    public Result<Void> sortFavorites(@Validated @RequestBody SortRequest request) {
        categoryService.sortFavorites(request);
        return Result.success();
    }

    @PutMapping("/{id}/favorite")
    public Result<CategoryVO> favorite(@PathVariable Long id, @Validated @RequestBody FavoriteRequest request) {
        return Result.success(categoryService.favorite(id, request));
    }
}
