package com.bookmark.service.impl;

import com.bookmark.common.constant.CommonConstant;
import com.bookmark.common.exception.BusinessException;
import com.bookmark.common.result.ResultCode;
import com.bookmark.common.utils.SecurityUtils;
import com.bookmark.dto.request.CategoryRequest;
import com.bookmark.dto.request.FavoriteRequest;
import com.bookmark.dto.request.SortOrderItem;
import com.bookmark.dto.request.SortRequest;
import com.bookmark.entity.BookmarkCategory;
import com.bookmark.mapper.CategoryMapper;
import com.bookmark.mapper.WebsiteMapper;
import com.bookmark.service.CategoryService;
import com.bookmark.vo.CategoryVO;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class CategoryServiceImpl implements CategoryService {

    private final CategoryMapper categoryMapper;
    private final WebsiteMapper websiteMapper;

    @Override
    public List<CategoryVO> list() {
        Long userId = SecurityUtils.getCurrentUserId();
        return categoryMapper.findByUserId(userId).stream()
                .map(this::toVO)
                .collect(Collectors.toList());
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public CategoryVO create(CategoryRequest request) {
        Long userId = SecurityUtils.getCurrentUserId();
        String name = request.getCategoryName().trim();
        Long parentId = normalizeParentId(request.getParentId());
        if (parentId > 0) {
            BookmarkCategory parent = requireOwned(parentId, userId);
            if (parent.getParentId() != null && parent.getParentId() > 0) {
                throw new BusinessException("仅支持两级分类，不能在二级分类下再建子分类");
            }
        }
        if (categoryMapper.countByUserIdAndName(userId, parentId, name, null) > 0) {
            throw new BusinessException(ResultCode.CONFLICT, "同级分类名称已存在");
        }
        Integer maxSort = categoryMapper.findMaxSortOrder(userId, parentId);
        BookmarkCategory category = new BookmarkCategory();
        category.setUserId(userId);
        category.setParentId(parentId);
        category.setCategoryName(name);
        category.setCategoryIcon(StringUtils.hasText(request.getCategoryIcon()) ? request.getCategoryIcon().trim() : null);
        category.setSortOrder(maxSort == null ? 0 : maxSort + 1);
        category.setIsFavorite(CommonConstant.PINNED_NO);
        category.setFavoriteSort(0);
        categoryMapper.insert(category);
        return toVO(categoryMapper.findByIdAndUserId(category.getId(), userId));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public CategoryVO update(Long id, CategoryRequest request) {
        Long userId = SecurityUtils.getCurrentUserId();
        BookmarkCategory existing = requireOwned(id, userId);
        String name = request.getCategoryName().trim();
        Long parentId = request.getParentId() == null
                ? normalizeParentId(existing.getParentId())
                : normalizeParentId(request.getParentId());

        if (parentId.equals(id)) {
            throw new BusinessException("分类不能将自己设为父分类");
        }
        if (parentId > 0) {
            BookmarkCategory parent = requireOwned(parentId, userId);
            if (parent.getParentId() != null && parent.getParentId() > 0) {
                throw new BusinessException("仅支持两级分类");
            }
            // 一级分类若已有子分类，不能降为二级
            if (normalizeParentId(existing.getParentId()) == 0
                    && !categoryMapper.findByParentId(userId, id).isEmpty()) {
                throw new BusinessException("该一级分类下仍有二级分类，无法改为二级分类");
            }
        }

        if (categoryMapper.countByUserIdAndName(userId, parentId, name, id) > 0) {
            throw new BusinessException(ResultCode.CONFLICT, "同级分类名称已存在");
        }
        existing.setCategoryName(name);
        existing.setParentId(parentId);
        if (request.getCategoryIcon() != null) {
            existing.setCategoryIcon(request.getCategoryIcon().trim());
        }
        categoryMapper.update(existing);
        return toVO(categoryMapper.findByIdAndUserId(id, userId));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void delete(Long id) {
        Long userId = SecurityUtils.getCurrentUserId();
        requireOwned(id, userId);

        List<Long> categoryIds = new ArrayList<>();
        categoryIds.add(id);
        List<BookmarkCategory> children = categoryMapper.findByParentId(userId, id);
        for (BookmarkCategory child : children) {
            categoryIds.add(child.getId());
        }
        if (websiteMapper.countByUserIdAndCategoryIds(userId, categoryIds) > 0) {
            throw new BusinessException("该分类下仍有网址，请先移除或删除网址后再删除分类");
        }

        // 空二级分类可随一级分类一并物理删除
        categoryMapper.physicalDeleteByParentId(userId, id);
        categoryMapper.physicalDelete(id, userId);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void sort(SortRequest request) {
        Long userId = SecurityUtils.getCurrentUserId();
        List<Long> ids = request.getIds();
        if (ids == null || ids.isEmpty()) {
            throw new BusinessException("排序列表不能为空");
        }
        Set<Long> unique = new HashSet<>(ids);
        if (unique.size() != ids.size()) {
            throw new BusinessException("排序 ID 存在重复");
        }
        if (categoryMapper.countByUserIdAndIds(userId, ids) != ids.size()) {
            throw new BusinessException(ResultCode.NOT_FOUND, "分类不存在");
        }
        List<SortOrderItem> items = new ArrayList<>(ids.size());
        for (int i = 0; i < ids.size(); i++) {
            SortOrderItem item = new SortOrderItem();
            item.setId(ids.get(i));
            item.setSortOrder(i);
            items.add(item);
        }
        categoryMapper.batchUpdateSortOrder(userId, items);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public CategoryVO favorite(Long id, FavoriteRequest request) {
        Long userId = SecurityUtils.getCurrentUserId();
        BookmarkCategory category = requireOwned(id, userId);
        if (normalizeParentId(category.getParentId()) != CommonConstant.ROOT_PARENT_ID) {
            throw new BusinessException("仅一级分类可设为首页常用");
        }
        boolean favorite = Boolean.TRUE.equals(request.getFavorite());
        int isFavorite = favorite ? CommonConstant.PINNED_YES : CommonConstant.PINNED_NO;
        int favoriteSort = 0;
        if (favorite) {
            Integer max = categoryMapper.findMaxFavoriteSort(userId);
            favoriteSort = max == null ? 0 : max + 1;
        }
        categoryMapper.updateFavorite(id, userId, isFavorite, favoriteSort);
        return toVO(categoryMapper.findByIdAndUserId(id, userId));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void sortFavorites(SortRequest request) {
        Long userId = SecurityUtils.getCurrentUserId();
        List<Long> ids = request.getIds();
        if (ids == null || ids.isEmpty()) {
            throw new BusinessException("常用排序列表不能为空");
        }
        Set<Long> unique = new HashSet<>(ids);
        if (unique.size() != ids.size()) {
            throw new BusinessException("排序 ID 存在重复");
        }
        for (Long id : ids) {
            BookmarkCategory category = requireOwned(id, userId);
            if (normalizeParentId(category.getParentId()) != CommonConstant.ROOT_PARENT_ID) {
                throw new BusinessException("仅一级分类可设为首页常用");
            }
        }
        List<SortOrderItem> items = new ArrayList<>(ids.size());
        for (int i = 0; i < ids.size(); i++) {
            SortOrderItem item = new SortOrderItem();
            item.setId(ids.get(i));
            item.setSortOrder(i);
            items.add(item);
        }
        categoryMapper.batchUpdateFavoriteSort(userId, items);
    }

    private Long normalizeParentId(Long parentId) {
        return parentId == null || parentId < 0 ? CommonConstant.ROOT_PARENT_ID : parentId;
    }

    private BookmarkCategory requireOwned(Long id, Long userId) {
        BookmarkCategory category = categoryMapper.findByIdAndUserId(id, userId);
        if (category == null) {
            throw new BusinessException(ResultCode.NOT_FOUND, "分类不存在");
        }
        return category;
    }

    private CategoryVO toVO(BookmarkCategory category) {
        return CategoryVO.builder()
                .id(category.getId())
                .parentId(category.getParentId())
                .categoryName(category.getCategoryName())
                .categoryIcon(category.getCategoryIcon())
                .sortOrder(category.getSortOrder())
                .isFavorite(category.getIsFavorite() == null ? 0 : category.getIsFavorite())
                .favoriteSort(category.getFavoriteSort() == null ? 0 : category.getFavoriteSort())
                .createTime(category.getCreateTime())
                .updateTime(category.getUpdateTime())
                .build();
    }
}
