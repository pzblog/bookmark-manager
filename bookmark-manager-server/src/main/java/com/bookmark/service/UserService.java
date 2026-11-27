package com.bookmark.service;

import com.bookmark.dto.request.ChangePasswordRequest;
import com.bookmark.dto.request.UpdateProfileRequest;
import com.bookmark.vo.UserVO;

public interface UserService {

    UserVO getProfile();

    UserVO updateProfile(UpdateProfileRequest request);

    void changePassword(ChangePasswordRequest request);
}
