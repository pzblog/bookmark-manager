package com.bookmark.service.impl;

import com.bookmark.common.constant.CommonConstant;
import com.bookmark.common.exception.BusinessException;
import com.bookmark.common.result.PageResult;
import com.bookmark.common.result.ResultCode;
import com.bookmark.common.utils.SecurityUtils;
import com.bookmark.common.utils.UrlSecurityUtils;
import com.bookmark.dto.request.SortOrderItem;
import com.bookmark.dto.request.SortRequest;
import com.bookmark.dto.request.WebsiteRequest;
import com.bookmark.entity.BookmarkCategory;
import com.bookmark.entity.BookmarkWebsite;
import com.bookmark.mapper.CategoryMapper;
import com.bookmark.mapper.WebsiteMapper;
import com.bookmark.service.WebsiteService;
import com.bookmark.vo.WebsiteStatsVO;
import com.bookmark.vo.WebsiteVO;
import com.github.pagehelper.PageHelper;
import com.github.pagehelper.PageInfo;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.util.StringUtils;

import java.util.ArrayList;
import java.util.Date;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class WebsiteServiceImpl implements WebsiteService {

    private final WebsiteMapper websiteMapper;
    private final CategoryMapper categoryMapper;
    private final PlatformTransactionManager transactionManager;

    @Override
    public PageResult<WebsiteVO> list(Long categoryId, Boolean uncategorized, String keyword, int pageNum, int pageSize) {
        Long userId = SecurityUtils.getCurrentUserId();
        pageNum = Math.max(pageNum, CommonConstant.DEFAULT_PAGE_NUM);
        pageSize = Math.min(Math.max(pageSize, 1), CommonConstant.MAX_PAGE_SIZE);

        if (categoryId != null) {
            requireCategoryOwned(categoryId, userId);
        }

        PageHelper.startPage(pageNum, pageSize);
        List<BookmarkWebsite> list = websiteMapper.findByUserId(userId, categoryId, uncategorized, trimKeyword(keyword));
        PageInfo<BookmarkWebsite> pageInfo = new PageInfo<>(list);
        Map<Long, BookmarkCategory> categoryMap = buildCategoryMap(userId);
        List<WebsiteVO> vos = list.stream()
                .map(item -> toVO(item, categoryMap))
                .collect(Collectors.toList());
        return PageResult.<WebsiteVO>builder()
                .total(pageInfo.getTotal())
                .pageNum(pageInfo.getPageNum())
                .pageSize(pageInfo.getPageSize())
                .list(vos)
                .build();
    }

    @Override
    public WebsiteVO getById(Long id) {
        Long userId = SecurityUtils.getCurrentUserId();
        BookmarkWebsite website = requireOwned(id, userId);
        return toVO(website, buildCategoryMap(userId));
    }

    @Override
    public WebsiteVO create(WebsiteRequest request) {
        Long userId = SecurityUtils.getCurrentUserId();
        // 入库允许内网地址；服务端抓图标时仍走 SSRF 防护
        String url = UrlSecurityUtils.normalizeUrl(request.getWebsiteUrl(), false);
        String domain = UrlSecurityUtils.extractDomain(url, false);
        // 保存不阻塞抓图标：用前端预览结果，没有则默认图（预览接口单独抓取且有总超时）
        String faviconUrl = StringUtils.hasText(request.getFaviconUrl())
                ? sanitizeFaviconUrl(request.getFaviconUrl().trim())
                : CommonConstant.DEFAULT_FAVICON;

        TransactionTemplate tx = new TransactionTemplate(transactionManager);
        try {
            return tx.execute(status -> {
                if (websiteMapper.countByUserIdAndUrl(userId, url, null) > 0) {
                    throw new BusinessException(ResultCode.CONFLICT, "该网址已收藏");
                }
                Long categoryId = resolveCategoryId(request.getCategoryId(), userId);
                Integer maxSort = websiteMapper.findMaxSortOrder(userId);
                BookmarkWebsite website = new BookmarkWebsite();
                website.setUserId(userId);
                website.setCategoryId(categoryId);
                website.setWebsiteName(request.getWebsiteName().trim());
                website.setWebsiteUrl(url);
                website.setWebsiteDomain(domain);
                website.setFaviconUrl(faviconUrl);
                website.setDescription(trimOrNull(request.getDescription()));
                website.setIsPinned(CommonConstant.PINNED_NO);
                website.setSortOrder(maxSort == null ? 0 : maxSort + 1);
                websiteMapper.insert(website);
                return getById(website.getId());
            });
        } catch (DuplicateKeyException e) {
            throw new BusinessException(ResultCode.CONFLICT, "该网址已收藏");
        }
    }

    @Override
    public WebsiteVO update(Long id, WebsiteRequest request) {
        Long userId = SecurityUtils.getCurrentUserId();
        BookmarkWebsite existing = requireOwned(id, userId);
        String url = UrlSecurityUtils.normalizeUrl(request.getWebsiteUrl(), false);
        String domain = UrlSecurityUtils.extractDomain(url, false);

        boolean urlChanged = !url.equals(existing.getWebsiteUrl());
        String faviconUrl;
        if (StringUtils.hasText(request.getFaviconUrl())) {
            faviconUrl = sanitizeFaviconUrl(request.getFaviconUrl().trim());
        } else if (urlChanged) {
            faviconUrl = CommonConstant.DEFAULT_FAVICON;
        } else {
            faviconUrl = existing.getFaviconUrl();
        }

        TransactionTemplate tx = new TransactionTemplate(transactionManager);
        try {
            return tx.execute(status -> {
                if (websiteMapper.countByUserIdAndUrl(userId, url, id) > 0) {
                    throw new BusinessException(ResultCode.CONFLICT, "该网址已收藏");
                }

                Long categoryId = request.getCategoryId();
                boolean clearCategory = false;
                if (categoryId != null) {
                    requireCategoryOwned(categoryId, userId);
                } else {
                    // 前端传 null 表示未分类
                    clearCategory = true;
                }

                BookmarkWebsite update = new BookmarkWebsite();
                update.setId(id);
                update.setUserId(userId);
                update.setWebsiteName(request.getWebsiteName().trim());
                update.setWebsiteUrl(url);
                update.setWebsiteDomain(domain);
                update.setFaviconUrl(faviconUrl);
                update.setDescription(request.getDescription() == null
                        ? existing.getDescription()
                        : trimOrNull(request.getDescription()));
                if (clearCategory) {
                    update.setClearCategory(true);
                } else {
                    update.setCategoryId(categoryId);
                }
                websiteMapper.update(update);
                return getById(id);
            });
        } catch (DuplicateKeyException e) {
            throw new BusinessException(ResultCode.CONFLICT, "该网址已收藏");
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void delete(Long id) {
        Long userId = SecurityUtils.getCurrentUserId();
        requireOwned(id, userId);
        websiteMapper.physicalDelete(id, userId);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public WebsiteVO pin(Long id, boolean pinned) {
        Long userId = SecurityUtils.getCurrentUserId();
        requireOwned(id, userId);
        websiteMapper.updatePin(id, userId, pinned ? CommonConstant.PINNED_YES : CommonConstant.PINNED_NO);
        return getById(id);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void sort(SortRequest request) {
        Long userId = SecurityUtils.getCurrentUserId();
        if (request.getItems() != null && !request.getItems().isEmpty()) {
            sortByItems(userId, request.getItems());
            return;
        }
        List<Long> ids = request.getIds();
        if (ids == null || ids.isEmpty()) {
            throw new BusinessException("排序列表不能为空");
        }
        Set<Long> unique = new HashSet<>(ids);
        if (unique.size() != ids.size()) {
            throw new BusinessException("排序 ID 存在重复");
        }
        if (websiteMapper.countByUserIdAndIds(userId, ids) != ids.size()) {
            throw new BusinessException(ResultCode.NOT_FOUND);
        }
        List<SortOrderItem> items = new ArrayList<>(ids.size());
        for (int i = 0; i < ids.size(); i++) {
            SortOrderItem item = new SortOrderItem();
            item.setId(ids.get(i));
            item.setSortOrder(i);
            items.add(item);
        }
        websiteMapper.batchUpdateSortOrder(userId, items);
    }

    private void sortByItems(Long userId, List<SortOrderItem> items) {
        List<Long> ids = new ArrayList<>(items.size());
        Set<Long> unique = new HashSet<>();
        for (SortOrderItem item : items) {
            if (item.getId() == null || item.getSortOrder() == null) {
                throw new BusinessException("排序项不完整");
            }
            if (!unique.add(item.getId())) {
                throw new BusinessException("排序 ID 存在重复");
            }
            ids.add(item.getId());
        }
        if (websiteMapper.countByUserIdAndIds(userId, ids) != ids.size()) {
            throw new BusinessException(ResultCode.NOT_FOUND);
        }
        websiteMapper.batchUpdateSortOrder(userId, items);
    }

    @Override
    public PageResult<WebsiteVO> search(String keyword, int pageNum, int pageSize) {
        return list(null, null, keyword, pageNum, pageSize);
    }

    @Override
    public WebsiteStatsVO stats() {
        Long userId = SecurityUtils.getCurrentUserId();
        Map<String, Object> row = websiteMapper.findStatsByUserId(userId);
        long total = 0L;
        Date lastUpdatedAt = null;
        if (row != null) {
            Object totalObj = row.get("totalCount");
            if (totalObj instanceof Number) {
                total = ((Number) totalObj).longValue();
            }
            Object lastObj = row.get("lastUpdatedAt");
            if (lastObj instanceof Date) {
                lastUpdatedAt = (Date) lastObj;
            }
        }
        return WebsiteStatsVO.builder()
                .totalCount(total)
                .lastUpdatedAt(lastUpdatedAt)
                .build();
    }

    private String sanitizeFaviconUrl(String faviconUrl) {
        return com.bookmark.common.utils.FaviconUtils.sanitize(faviconUrl);
    }

    private Long resolveCategoryId(Long categoryId, Long userId) {
        if (categoryId == null) {
            return null;
        }
        requireCategoryOwned(categoryId, userId);
        return categoryId;
    }

    private void requireCategoryOwned(Long categoryId, Long userId) {
        BookmarkCategory category = categoryMapper.findByIdAndUserId(categoryId, userId);
        if (category == null) {
            throw new BusinessException(ResultCode.NOT_FOUND, "分类不存在");
        }
    }

    private BookmarkWebsite requireOwned(Long id, Long userId) {
        BookmarkWebsite website = websiteMapper.findByIdAndUserId(id, userId);
        if (website == null) {
            throw new BusinessException(ResultCode.NOT_FOUND, "网站不存在");
        }
        return website;
    }

    private Map<Long, BookmarkCategory> buildCategoryMap(Long userId) {
        Map<Long, BookmarkCategory> map = new HashMap<>();
        for (BookmarkCategory category : categoryMapper.findByUserId(userId)) {
            map.put(category.getId(), category);
        }
        return map;
    }

    private WebsiteVO toVO(BookmarkWebsite website, Map<Long, BookmarkCategory> categoryMap) {
        Long categoryId = website.getCategoryId();
        String categoryName = null;
        String parentCategoryName = null;
        Long parentCategoryId = null;
        String categoryPath = null;
        if (categoryId != null) {
            BookmarkCategory category = categoryMap.get(categoryId);
            if (category != null) {
                categoryName = category.getCategoryName();
                if (category.getParentId() != null && category.getParentId() > 0) {
                    parentCategoryId = category.getParentId();
                    BookmarkCategory parent = categoryMap.get(category.getParentId());
                    if (parent != null) {
                        parentCategoryName = parent.getCategoryName();
                        categoryPath = parent.getCategoryName() + " / " + category.getCategoryName();
                    } else {
                        categoryPath = formatLegacyPath(category.getCategoryName());
                    }
                } else {
                    categoryPath = formatLegacyPath(category.getCategoryName());
                }
            }
        }
        return WebsiteVO.builder()
                .id(website.getId())
                .categoryId(categoryId)
                .parentCategoryId(parentCategoryId)
                .categoryName(categoryName)
                .parentCategoryName(parentCategoryName)
                .categoryPath(categoryPath)
                .websiteName(website.getWebsiteName())
                .websiteUrl(website.getWebsiteUrl())
                .websiteDomain(website.getWebsiteDomain())
                .faviconUrl(StringUtils.hasText(website.getFaviconUrl())
                        ? website.getFaviconUrl() : CommonConstant.DEFAULT_FAVICON)
                .description(website.getDescription())
                .isPinned(website.getIsPinned())
                .sortOrder(website.getSortOrder())
                .createTime(website.getCreateTime())
                .updateTime(website.getUpdateTime())
                .build();
    }

    /** 兼容历史导入产生的「工作/邮箱」扁平分类名 */
    private String formatLegacyPath(String name) {
        if (!StringUtils.hasText(name)) {
            return null;
        }
        if (!name.contains("/")) {
            return name;
        }
        String[] parts = name.split("/");
        StringBuilder sb = new StringBuilder();
        for (String part : parts) {
            String trimmed = part.trim();
            if (!StringUtils.hasText(trimmed)) {
                continue;
            }
            if (sb.length() > 0) {
                sb.append(" / ");
            }
            sb.append(trimmed);
        }
        return sb.length() == 0 ? name : sb.toString();
    }

    private String trimKeyword(String keyword) {
        return StringUtils.hasText(keyword) ? keyword.trim() : null;
    }

    private String trimOrNull(String value) {
        if (!StringUtils.hasText(value)) {
            return null;
        }
        return value.trim();
    }
}
