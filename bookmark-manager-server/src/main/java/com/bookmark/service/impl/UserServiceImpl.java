package com.bookmark.service.impl;

import com.bookmark.common.exception.BusinessException;
import com.bookmark.common.result.ResultCode;
import com.bookmark.common.utils.SecurityUtils;
import com.bookmark.dto.request.ChangePasswordRequest;
import com.bookmark.dto.request.UpdateProfileRequest;
import com.bookmark.entity.User;
import com.bookmark.mapper.UserMapper;
import com.bookmark.service.UserService;
import com.bookmark.vo.UserVO;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

@Service
@RequiredArgsConstructor
public class UserServiceImpl implements UserService {

    private final UserMapper userMapper;
    private final PasswordEncoder passwordEncoder;

    @Override
    public UserVO getProfile() {
        User user = requireCurrentUser();
        return toUserVO(user);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public UserVO updateProfile(UpdateProfileRequest request) {
        User user = requireCurrentUser();
        User update = new User();
        update.setId(user.getId());
        if (request.getNickname() != null) {
            update.setNickname(request.getNickname().trim());
        }
        if (request.getAvatar() != null) {
            update.setAvatar(request.getAvatar().trim());
        }
        userMapper.updateProfile(update);
        return toUserVO(requireCurrentUser());
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void changePassword(ChangePasswordRequest request) {
        User user = requireCurrentUser();
        if (!passwordEncoder.matches(request.getOldPassword(), user.getPassword())) {
            throw new BusinessException("当前密码不正确");
        }
        if (!request.getNewPassword().equals(request.getConfirmPassword())) {
            throw new BusinessException("两次输入的新密码不一致");
        }
        if (passwordEncoder.matches(request.getNewPassword(), user.getPassword())) {
            throw new BusinessException("新密码不能与当前密码相同");
        }
        userMapper.updatePassword(user.getId(), passwordEncoder.encode(request.getNewPassword()));
    }

    private User requireCurrentUser() {
        User user = userMapper.findById(SecurityUtils.getCurrentUserId());
        if (user == null) {
            throw new BusinessException(ResultCode.UNAUTHORIZED);
        }
        return user;
    }

    private UserVO toUserVO(User user) {
        return UserVO.builder()
                .id(user.getId())
                .email(user.getEmail())
                .nickname(StringUtils.hasText(user.getNickname()) ? user.getNickname() : user.getEmail())
                .avatar(user.getAvatar())
                .emailVerified(user.getEmailVerified())
                .createTime(user.getCreateTime())
                .build();
    }
}
