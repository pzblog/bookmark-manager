package com.bookmark.mapper;

import com.bookmark.dto.request.SortOrderItem;
import com.bookmark.entity.BookmarkCategory;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

@Mapper
public interface CategoryMapper {

    BookmarkCategory findByIdAndUserId(@Param("id") Long id, @Param("userId") Long userId);

    List<BookmarkCategory> findByUserId(@Param("userId") Long userId);

    List<BookmarkCategory> findByParentId(@Param("userId") Long userId, @Param("parentId") Long parentId);

    int insert(BookmarkCategory category);

    int update(BookmarkCategory category);

    int logicalDelete(@Param("id") Long id, @Param("userId") Long userId);

    int logicalDeleteByParentId(@Param("userId") Long userId, @Param("parentId") Long parentId);

    int physicalDelete(@Param("id") Long id, @Param("userId") Long userId);

    int physicalDeleteByParentId(@Param("userId") Long userId, @Param("parentId") Long parentId);

    int updateSortOrder(@Param("id") Long id, @Param("userId") Long userId, @Param("sortOrder") Integer sortOrder);

    int countByUserIdAndIds(@Param("userId") Long userId, @Param("ids") List<Long> ids);

    int batchUpdateSortOrder(@Param("userId") Long userId, @Param("items") List<SortOrderItem> items);

    Integer findMaxSortOrder(@Param("userId") Long userId, @Param("parentId") Long parentId);

    Integer findMaxFavoriteSort(@Param("userId") Long userId);

    int updateFavorite(@Param("id") Long id,
                       @Param("userId") Long userId,
                       @Param("isFavorite") Integer isFavorite,
                       @Param("favoriteSort") Integer favoriteSort);

    int batchUpdateFavoriteSort(@Param("userId") Long userId, @Param("items") List<SortOrderItem> items);

    int countByUserIdAndName(@Param("userId") Long userId,
                             @Param("parentId") Long parentId,
                             @Param("categoryName") String categoryName,
                             @Param("excludeId") Long excludeId);
}
