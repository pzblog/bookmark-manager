package com.bookmark.controller;

import com.bookmark.common.result.Result;
import com.bookmark.dto.request.ChangePasswordRequest;
import com.bookmark.dto.request.UpdateProfileRequest;
import com.bookmark.service.UserService;
import com.bookmark.vo.UserVO;
import lombok.RequiredArgsConstructor;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/user")
@RequiredArgsConstructor
public class UserController {

    private final UserService userService;

    @GetMapping("/profile")
    public Result<UserVO> profile() {
        return Result.success(userService.getProfile());
    }

    @PutMapping("/profile")
    public Result<UserVO> updateProfile(@Validated @RequestBody UpdateProfileRequest request) {
        return Result.success(userService.updateProfile(request));
    }

    @PutMapping("/password")
    public Result<Void> changePassword(@Validated @RequestBody ChangePasswordRequest request) {
        userService.changePassword(request);
        return Result.success();
    }
}
