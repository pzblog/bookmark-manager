package com.bookmark.vo;

import lombok.Builder;
import lombok.Data;

import java.util.Date;

@Data
@Builder
public class UserVO {

    private Long id;
    private String email;
    private String nickname;
    private String avatar;
    private Integer emailVerified;
    private Date createTime;
}
