package com.bookmark.mapper;

import com.bookmark.dto.request.SortOrderItem;
import com.bookmark.entity.BookmarkWebsite;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.Date;
import java.util.List;

@Mapper
public interface WebsiteMapper {

    BookmarkWebsite findByIdAndUserId(@Param("id") Long id, @Param("userId") Long userId);

    List<BookmarkWebsite> findByUserId(@Param("userId") Long userId,
                                       @Param("categoryId") Long categoryId,
                                       @Param("uncategorized") Boolean uncategorized,
                                       @Param("keyword") String keyword);

    int insert(BookmarkWebsite website);

    int update(BookmarkWebsite website);

    int logicalDelete(@Param("id") Long id, @Param("userId") Long userId);

    int physicalDelete(@Param("id") Long id, @Param("userId") Long userId);

    int countByUserIdAndCategoryId(@Param("userId") Long userId, @Param("categoryId") Long categoryId);

    int countByUserIdAndCategoryIds(@Param("userId") Long userId, @Param("categoryIds") List<Long> categoryIds);

    java.util.Map<String, Object> findStatsByUserId(@Param("userId") Long userId);

    int updatePin(@Param("id") Long id, @Param("userId") Long userId, @Param("isPinned") Integer isPinned);

    int updateSortOrder(@Param("id") Long id, @Param("userId") Long userId, @Param("sortOrder") Integer sortOrder);

    int countByUserIdAndIds(@Param("userId") Long userId, @Param("ids") List<Long> ids);

    int batchUpdateSortOrder(@Param("userId") Long userId, @Param("items") List<SortOrderItem> items);

    Integer findMaxSortOrder(@Param("userId") Long userId);

    long countByUserId(@Param("userId") Long userId);

    Date findLatestUpdateTime(@Param("userId") Long userId);

    int clearCategoryId(@Param("userId") Long userId, @Param("categoryId") Long categoryId);

    int countByUserIdAndUrl(@Param("userId") Long userId, @Param("websiteUrl") String websiteUrl,
                            @Param("excludeId") Long excludeId);

    List<String> findExistingUrls(@Param("userId") Long userId, @Param("urls") List<String> urls);

    int batchInsert(@Param("list") List<BookmarkWebsite> list);
}
