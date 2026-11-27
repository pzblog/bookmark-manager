package com.bookmark.common.constant;

public final class CommonConstant {

    private CommonConstant() {
    }

    public static final int STATUS_ENABLED = 1;
    public static final int STATUS_DISABLED = 0;

    public static final int DELETED_NO = 0;
    public static final int DELETED_YES = 1;

    public static final int PINNED_YES = 1;
    public static final int PINNED_NO = 0;

    public static final long ROOT_PARENT_ID = 0L;

    public static final int ICON_FETCH_PENDING = 0;
    public static final int ICON_FETCH_SUCCESS = 1;
    public static final int ICON_FETCH_FAILED = 2;

    public static final int DEFAULT_PAGE_NUM = 1;
    public static final int DEFAULT_PAGE_SIZE = 30;
    /** 首页按分类分组需要尽量一次拉全；个人书签场景允许更大页容量 */
    public static final int MAX_PAGE_SIZE = 2000;

    public static final String TOKEN_HEADER = "Authorization";
    public static final String TOKEN_PREFIX = "Bearer ";

    public static final String DEFAULT_FAVICON = "/default-favicon.svg";
}
