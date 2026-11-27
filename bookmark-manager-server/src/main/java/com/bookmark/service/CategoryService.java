package com.bookmark.service;

import com.bookmark.dto.request.CategoryRequest;
import com.bookmark.dto.request.FavoriteRequest;
import com.bookmark.dto.request.SortRequest;
import com.bookmark.vo.CategoryVO;

import java.util.List;

public interface CategoryService {

    List<CategoryVO> list();

    CategoryVO create(CategoryRequest request);

    CategoryVO update(Long id, CategoryRequest request);

    void delete(Long id);

    void sort(SortRequest request);

    CategoryVO favorite(Long id, FavoriteRequest request);

    void sortFavorites(SortRequest request);
}
