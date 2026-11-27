package com.bookmark.mapper;

import com.bookmark.entity.BookmarkIconCache;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface IconCacheMapper {

    BookmarkIconCache findByDomain(@Param("websiteDomain") String websiteDomain);

    int insert(BookmarkIconCache cache);

    int update(BookmarkIconCache cache);
}
