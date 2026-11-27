package com.bookmark.dto.request;

import lombok.Data;

import javax.validation.constraints.Size;

@Data
public class UpdateProfileRequest {

    @Size(max = 64, message = "昵称长度不能超过64")
    private String nickname;

    @Size(max = 512, message = "头像地址过长")
    private String avatar;
}
