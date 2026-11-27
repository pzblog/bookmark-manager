package com.bookmark.service.impl;

import com.bookmark.common.constant.CommonConstant;
import com.bookmark.common.exception.BusinessException;
import com.bookmark.common.result.ResultCode;
import com.bookmark.common.utils.SecurityUtils;
import com.bookmark.dto.request.LoginRequest;
import com.bookmark.dto.request.RegisterRequest;
import com.bookmark.entity.User;
import com.bookmark.mapper.UserMapper;
import com.bookmark.security.JwtTokenProvider;
import com.bookmark.security.LoginUser;
import com.bookmark.service.AuthService;
import com.bookmark.vo.LoginVO;
import com.bookmark.vo.UserVO;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

@Slf4j
@Service
@RequiredArgsConstructor
public class AuthServiceImpl implements AuthService {

    private final UserMapper userMapper;
    private final PasswordEncoder passwordEncoder;
    private final AuthenticationManager authenticationManager;
    private final JwtTokenProvider jwtTokenProvider;

    @Value("${bookmark.mail.enabled:false}")
    private boolean mailEnabled;

    @Override
    @Transactional(rollbackFor = Exception.class)
    public UserVO register(RegisterRequest request) {
        if (!request.getPassword().equals(request.getConfirmPassword())) {
            throw new BusinessException("两次输入的密码不一致");
        }
        String email = request.getEmail().trim().toLowerCase();
        if (userMapper.countByEmail(email) > 0) {
            throw new BusinessException(ResultCode.CONFLICT, "该邮箱已被注册");
        }

        User user = new User();
        user.setEmail(email);
        user.setPassword(passwordEncoder.encode(request.getPassword()));
        user.setNickname(email.contains("@") ? email.substring(0, email.indexOf('@')) : email);
        user.setAvatar(null);
        user.setStatus(CommonConstant.STATUS_ENABLED);
        // SMTP 未启用时本地开发模式：标记为已验证，避免阻塞流程
        user.setEmailVerified(mailEnabled ? 0 : 1);
        userMapper.insert(user);

        if (mailEnabled) {
            log.info("Mail enabled, email verification code flow reserved for userId={}", user.getId());
        } else {
            log.info("Local dev mode: skip email verification for userId={}", user.getId());
        }
        return toUserVO(user);
    }

    @Override
    public LoginVO login(LoginRequest request) {
        Authentication authentication = authenticationManager.authenticate(
                new UsernamePasswordAuthenticationToken(request.getEmail().trim().toLowerCase(), request.getPassword())
        );
        LoginUser loginUser = (LoginUser) authentication.getPrincipal();
        String token = jwtTokenProvider.generateToken(loginUser.getId(), loginUser.getEmail());
        return LoginVO.builder()
                .token(token)
                .tokenType("Bearer")
                .expiresIn(jwtTokenProvider.getExpirationMs() / 1000)
                .user(UserVO.builder()
                        .id(loginUser.getId())
                        .email(loginUser.getEmail())
                        .nickname(loginUser.getNickname())
                        .avatar(loginUser.getAvatar())
                        .build())
                .build();
    }

    @Override
    public UserVO me() {
        Long userId = SecurityUtils.getCurrentUserId();
        User user = userMapper.findById(userId);
        if (user == null) {
            throw new BusinessException(ResultCode.UNAUTHORIZED);
        }
        return toUserVO(user);
    }

    @Override
    public void logout() {
        // 无状态 JWT，前端清除 Token 即可
        log.debug("User logout, userId={}", SecurityUtils.getCurrentUserId());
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
