package com.bookmark.service.impl;

import com.bookmark.common.constant.CommonConstant;
import com.bookmark.common.exception.BusinessException;
import com.bookmark.common.result.ResultCode;
import com.bookmark.common.utils.FaviconUtils;
import com.bookmark.common.utils.SecurityUtils;
import com.bookmark.dto.request.ImportConfirmRequest;
import com.bookmark.entity.BookmarkCategory;
import com.bookmark.entity.BookmarkWebsite;
import com.bookmark.mapper.CategoryMapper;
import com.bookmark.mapper.WebsiteMapper;
import com.bookmark.service.FaviconService;
import com.bookmark.service.ImportService;
import com.bookmark.service.importing.ChromeBookmarkParser;
import com.bookmark.service.importing.ImportSessionStore;
import com.bookmark.vo.ImportBatchItemVO;
import com.bookmark.vo.ImportPreviewVO;
import com.bookmark.vo.ImportResultVO;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.util.StringUtils;
import org.springframework.web.multipart.MultipartFile;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

@Slf4j
@Service
@RequiredArgsConstructor
public class ImportServiceImpl implements ImportService {

    private static final long MAX_FILE_SIZE = 10 * 1024 * 1024L;
    private static final int MAX_ITEMS = 5000;
    private static final int URL_LOOKUP_BATCH = 200;
    private static final int PREVIEW_SAMPLE_SIZE = 50;
    private static final int DEFAULT_IMPORT_BATCH_SIZE = 1;
    private static final int MAX_IMPORT_BATCH_SIZE = 50;

    private final WebsiteMapper websiteMapper;
    private final CategoryMapper categoryMapper;
    private final ImportSessionStore importSessionStore;
    private final FaviconService faviconService;
    private final PlatformTransactionManager transactionManager;

    @Override
    public ImportPreviewVO preview(MultipartFile file) {
        Long userId = SecurityUtils.getCurrentUserId();
        validateFile(file);

        ChromeBookmarkParser.ParseResult parsed;
        try {
            parsed = ChromeBookmarkParser.parse(file.getInputStream(), file.getOriginalFilename());
        } catch (BusinessException e) {
            throw e;
        } catch (Exception e) {
            log.warn("Parse chrome bookmark failed: {}", e.getMessage());
            throw new BusinessException("书签文件解析失败");
        }

        if (parsed.getTotalDiscovered() == 0) {
            throw new BusinessException("未解析到有效书签");
        }
        if (parsed.getValidItems().size() > MAX_ITEMS) {
            throw new BusinessException("单次导入最多支持 " + MAX_ITEMS + " 条书签");
        }

        // 文件内去重（保留首次出现），并统计文件内重复
        Map<String, ChromeBookmarkParser.ParsedItem> unique = new LinkedHashMap<>();
        int fileDuplicateCount = 0;
        for (ChromeBookmarkParser.ParsedItem item : parsed.getValidItems()) {
            if (!unique.containsKey(item.getUrl())) {
                unique.put(item.getUrl(), item);
            } else {
                fileDuplicateCount++;
            }
        }

        Set<String> existing = findExistingUrls(userId, new ArrayList<>(unique.keySet()));

        List<ImportSessionStore.ImportReadyItem> readyItems = new ArrayList<>();
        List<ImportPreviewVO.ImportItemVO> previewItems = new ArrayList<>();
        int dbDuplicateCount = 0;

        for (ChromeBookmarkParser.ParsedItem item : unique.values()) {
            boolean duplicate = existing.contains(item.getUrl());
            if (duplicate) {
                dbDuplicateCount++;
            } else {
                ImportSessionStore.ImportReadyItem ready = new ImportSessionStore.ImportReadyItem();
                ready.setWebsiteName(item.getName());
                ready.setWebsiteUrl(item.getUrl());
                ready.setWebsiteDomain(item.getDomain());
                ready.setCategoryName(item.getCategoryName());
                ready.setFaviconUrl(resolveImportFaviconFromHtml(item.getIcon()));
                readyItems.add(ready);
            }
            if (previewItems.size() < PREVIEW_SAMPLE_SIZE) {
                previewItems.add(ImportPreviewVO.ImportItemVO.builder()
                        .websiteName(item.getName())
                        .websiteUrl(item.getUrl())
                        .categoryName(item.getCategoryName())
                        .duplicate(duplicate)
                        .invalid(false)
                        .build());
            }
        }
        int duplicateCount = fileDuplicateCount + dbDuplicateCount;

        String token = importSessionStore.put(
                userId,
                parsed,
                readyItems,
                duplicateCount,
                parsed.getInvalidCount()
        );

        return ImportPreviewVO.builder()
                .importToken(token)
                .fileName(file.getOriginalFilename())
                .totalCount(parsed.getTotalDiscovered())
                .folderCount(parsed.getFolderCount())
                .importableCount(readyItems.size())
                .newCount(readyItems.size())
                .duplicateCount(duplicateCount)
                .invalidCount(parsed.getInvalidCount())
                .items(previewItems)
                .build();
    }

    @Override
    public ImportResultVO confirm(ImportConfirmRequest request) {
        Long userId = SecurityUtils.getCurrentUserId();
        final String importToken = request.getImportToken();
        ImportSessionStore.Session session = importSessionStore.require(userId, importToken);
        List<ImportSessionStore.ImportReadyItem> allItems = session.getReadyItems();
        int total = allItems == null ? 0 : allItems.size();
        if (total == 0) {
            importSessionStore.remove(importToken);
            return buildProgressResult(session, 0, 0, 0, true, java.util.Collections.emptyList());
        }

        int batchSize = request.getBatchSize() == null ? DEFAULT_IMPORT_BATCH_SIZE : request.getBatchSize();
        batchSize = Math.max(1, Math.min(batchSize, MAX_IMPORT_BATCH_SIZE));

        int from;
        synchronized (session) {
            from = session.getCursor().get();
            if (from >= total) {
                importSessionStore.remove(importToken);
                return buildProgressResult(session, 0, 0, 0, true, java.util.Collections.emptyList());
            }
        }
        int to = Math.min(from + batchSize, total);
        List<ImportSessionStore.ImportReadyItem> batchItems = new ArrayList<>(allItems.subList(from, to));

        // 按域名解析绝对图标 URL（页面 link → /favicon.ico），失败则默认图
        enrichFaviconsByDomain(session, batchItems);

        TransactionTemplate tx = new TransactionTemplate(transactionManager);
        return tx.execute(status -> {
            List<String> urls = new ArrayList<>(batchItems.size());
            for (ImportSessionStore.ImportReadyItem item : batchItems) {
                urls.add(item.getWebsiteUrl());
            }
            Set<String> existing = findExistingUrls(userId, urls);

            Map<String, Long> categoryCache;
            int sortBase;
            synchronized (session) {
                if (!session.isCategoryCacheReady()) {
                    for (BookmarkCategory category : categoryMapper.findByUserId(userId)) {
                        Long parentId = category.getParentId() == null ? 0L : category.getParentId();
                        session.getCategoryCache().put(
                                cacheKey(parentId, category.getCategoryName()), category.getId());
                    }
                    session.setCategoryCacheReady(true);
                }
                if (session.getNextSortOrder() == null) {
                    Integer maxSort = websiteMapper.findMaxSortOrder(userId);
                    session.setNextSortOrder(maxSort == null ? 0 : maxSort + 1);
                }
                categoryCache = session.getCategoryCache();
                sortBase = session.getNextSortOrder();
            }

            int batchSuccess = 0;
            int batchFailed = 0;
            int batchDuplicate = 0;
            List<ImportBatchItemVO> batchResults = new ArrayList<>(batchItems.size());

            for (ImportSessionStore.ImportReadyItem item : batchItems) {
                try {
                    if (existing.contains(item.getWebsiteUrl())) {
                        batchDuplicate++;
                        batchResults.add(ImportBatchItemVO.builder()
                                .websiteName(item.getWebsiteName())
                                .websiteUrl(item.getWebsiteUrl())
                                .categoryName(item.getCategoryName())
                                .status("duplicate")
                                .message("已收藏，跳过")
                                .build());
                        continue;
                    }

                    Long categoryId = null;
                    if (StringUtils.hasText(item.getCategoryName())) {
                        synchronized (session) {
                            categoryId = resolveOrCreateCategoryPath(
                                    userId, item.getCategoryName().trim(), categoryCache);
                        }
                    }

                    BookmarkWebsite website = new BookmarkWebsite();
                    website.setUserId(userId);
                    website.setCategoryId(categoryId);
                    website.setWebsiteName(item.getWebsiteName());
                    website.setWebsiteUrl(item.getWebsiteUrl());
                    website.setWebsiteDomain(item.getWebsiteDomain());
                    website.setFaviconUrl(item.getFaviconUrl());
                    website.setDescription(null);
                    website.setIsPinned(CommonConstant.PINNED_NO);
                    website.setSortOrder(sortBase++);
                    websiteMapper.insert(website);
                    existing.add(item.getWebsiteUrl());
                    batchSuccess++;
                    batchResults.add(ImportBatchItemVO.builder()
                            .websiteName(item.getWebsiteName())
                            .websiteUrl(item.getWebsiteUrl())
                            .categoryName(item.getCategoryName())
                            .status("success")
                            .message("已导入")
                            .build());
                } catch (Exception e) {
                    log.warn("Import item failed: url={}, reason={}", item.getWebsiteUrl(), e.getMessage());
                    batchFailed++;
                    batchResults.add(ImportBatchItemVO.builder()
                            .websiteName(item.getWebsiteName())
                            .websiteUrl(item.getWebsiteUrl())
                            .categoryName(item.getCategoryName())
                            .status("failed")
                            .message("导入失败")
                            .build());
                }
            }

            final boolean finished;
            synchronized (session) {
                session.setNextSortOrder(sortBase);
                session.getSuccessCount().addAndGet(batchSuccess);
                session.getFailedCount().addAndGet(batchFailed);
                session.getConfirmDuplicateCount().addAndGet(batchDuplicate);
                session.getCursor().set(to);
                finished = to >= total;
            }

            if (finished) {
                TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                    @Override
                    public void afterCommit() {
                        importSessionStore.remove(importToken);
                    }
                });
            }

            return buildProgressResult(session, batchSuccess, batchFailed, batchDuplicate, finished, batchResults);
        });
    }

    private ImportResultVO buildProgressResult(ImportSessionStore.Session session,
                                               int batchSuccess,
                                               int batchFailed,
                                               int batchDuplicate,
                                               boolean finished,
                                               List<ImportBatchItemVO> items) {
        int total = session.getReadyItems() == null ? 0 : session.getReadyItems().size();
        int processed = session.getCursor().get();
        int success = session.getSuccessCount().get();
        int failed = session.getFailedCount().get();
        int duplicate = session.getDuplicateCount() + session.getConfirmDuplicateCount().get();
        return ImportResultVO.builder()
                .batchSuccessCount(batchSuccess)
                .batchFailedCount(batchFailed)
                .batchDuplicateCount(batchDuplicate)
                .successCount(success)
                .failedCount(failed)
                .duplicateCount(duplicate)
                .invalidCount(session.getInvalidCount())
                .skippedCount(duplicate + session.getInvalidCount())
                .processedCount(processed)
                .totalCount(total)
                .finished(finished)
                .items(items)
                .build();
    }

    /**
     * 将导入路径映射为两级分类：第一段为一级，其余合并为二级。
     * 例：工作/邮箱 -> L1=工作, L2=邮箱；工作/邮箱/企业 -> L1=工作, L2=邮箱/企业
     */
    private Long resolveOrCreateCategoryPath(Long userId, String path, Map<String, Long> cache) {
        String[] parts = path.split("/");
        List<String> segments = new ArrayList<>();
        for (String part : parts) {
            if (StringUtils.hasText(part)) {
                segments.add(part.trim());
            }
        }
        if (segments.isEmpty()) {
            return null;
        }
        Long level1Id = resolveOrCreateCategory(userId, CommonConstant.ROOT_PARENT_ID, segments.get(0), cache);
        if (segments.size() == 1) {
            return level1Id;
        }
        StringBuilder level2 = new StringBuilder();
        for (int i = 1; i < segments.size(); i++) {
            if (i > 1) {
                level2.append('/');
            }
            level2.append(segments.get(i));
        }
        return resolveOrCreateCategory(userId, level1Id, level2.toString(), cache);
    }

    private Long resolveOrCreateCategory(Long userId, Long parentId, String name, Map<String, Long> cache) {
        String normalizedName = truncateCategoryName(name);
        String key = cacheKey(parentId, normalizedName);
        Long id = cache.get(key);
        if (id != null) {
            return id;
        }
        Integer maxSort = categoryMapper.findMaxSortOrder(userId, parentId);
        BookmarkCategory category = new BookmarkCategory();
        category.setUserId(userId);
        category.setParentId(parentId);
        category.setCategoryName(normalizedName);
        category.setCategoryIcon(null);
        category.setSortOrder(maxSort == null ? 0 : maxSort + 1);
        category.setIsFavorite(CommonConstant.PINNED_NO);
        category.setFavoriteSort(0);
        categoryMapper.insert(category);
        cache.put(key, category.getId());
        return category.getId();
    }

    private String truncateCategoryName(String name) {
        String value = name == null ? "" : name.trim();
        if (value.length() <= 64) {
            return value;
        }
        return value.substring(0, 64);
    }

    private String cacheKey(Long parentId, String name) {
        long pid = parentId == null ? 0L : parentId;
        return pid + ":" + name.toLowerCase(Locale.ROOT);
    }

    private Set<String> findExistingUrls(Long userId, List<String> urls) {
        Set<String> existing = new HashSet<>();
        if (urls == null || urls.isEmpty()) {
            return existing;
        }
        for (int i = 0; i < urls.size(); i += URL_LOOKUP_BATCH) {
            List<String> sub = urls.subList(i, Math.min(i + URL_LOOKUP_BATCH, urls.size()));
            existing.addAll(websiteMapper.findExistingUrls(userId, sub));
        }
        return existing;
    }

    /**
     * 预览阶段：仅保留书签 HTML 中已是 http(s) 的 ICON；base64 忽略，确认时再解析。
     */
    private String resolveImportFaviconFromHtml(String icon) {
        String normalized = FaviconUtils.normalize(icon);
        if (normalized != null && (normalized.startsWith("http://") || normalized.startsWith("https://"))) {
            return normalized;
        }
        return CommonConstant.DEFAULT_FAVICON;
    }

    /**
     * 确认导入：按域名去重解析绝对图标地址（会话内存 → DB 缓存 → 抓页面 / 回退 favicon.ico）。
     */
    private void enrichFaviconsByDomain(ImportSessionStore.Session session,
                                        List<ImportSessionStore.ImportReadyItem> items) {
        Map<String, String> domainFavicon = session.getFaviconByDomain();
        for (ImportSessionStore.ImportReadyItem item : items) {
            if (FaviconUtils.isUsable(item.getFaviconUrl())) {
                continue;
            }
            String domain = item.getWebsiteDomain();
            if (!StringUtils.hasText(domain)) {
                item.setFaviconUrl(CommonConstant.DEFAULT_FAVICON);
                continue;
            }
            String resolved;
            synchronized (session) {
                resolved = domainFavicon.get(domain);
            }
            if (resolved == null) {
                try {
                    resolved = faviconService.resolveFavicon(item.getWebsiteUrl());
                } catch (Exception e) {
                    log.debug("Import favicon resolve failed, domain={}, reason={}", domain, e.getMessage());
                    resolved = CommonConstant.DEFAULT_FAVICON;
                }
                resolved = FaviconUtils.sanitize(resolved);
                if (!FaviconUtils.isUsable(resolved)) {
                    resolved = CommonConstant.DEFAULT_FAVICON;
                }
                synchronized (session) {
                    domainFavicon.put(domain, resolved);
                }
            }
            item.setFaviconUrl(resolved);
        }
    }

    private void validateFile(MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new BusinessException("请上传书签文件");
        }
        if (file.getSize() > MAX_FILE_SIZE) {
            throw new BusinessException("文件大小不能超过 10MB");
        }
        String filename = file.getOriginalFilename();
        if (filename == null) {
            throw new BusinessException("仅支持 Chrome 导出的 HTML / HTM 书签文件");
        }
        String lower = filename.toLowerCase(Locale.ROOT);
        if (!lower.endsWith(".html") && !lower.endsWith(".htm")) {
            throw new BusinessException("仅支持 Chrome 导出的 HTML / HTM 书签文件");
        }
        String contentType = file.getContentType();
        if (contentType != null
                && !contentType.contains("html")
                && !contentType.contains("octet-stream")
                && !contentType.contains("text")) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "文件类型不正确");
        }
    }
}
