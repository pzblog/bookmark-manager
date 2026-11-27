package com.bookmark.service;

import com.bookmark.vo.FaviconPreviewVO;

public interface FaviconService {

    FaviconPreviewVO preview(String url);

    String resolveFavicon(String url);

    /** 仅查本地图标缓存，不发起网络请求；无命中返回 null */
    String resolveFaviconFromCache(String url);
}
