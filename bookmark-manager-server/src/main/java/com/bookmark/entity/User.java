package com.bookmark.entity;

import lombok.Data;

import java.util.Date;

@Data
public class User {

    private Long id;
    private String email;
    private String password;
    private String nickname;
    private String avatar;
    private Integer status;
    private Integer emailVerified;
    private Date createTime;
    private Date updateTime;
    private Integer deleted;
}
