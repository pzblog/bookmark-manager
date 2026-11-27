package com.bookmark.security;

import com.bookmark.common.constant.CommonConstant;
import com.bookmark.entity.User;
import com.bookmark.mapper.UserMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class CustomUserDetailsService implements UserDetailsService {

    private final UserMapper userMapper;

    @Override
    public UserDetails loadUserByUsername(String email) throws UsernameNotFoundException {
        User user = userMapper.findByEmail(email);
        if (user == null || CommonConstant.DELETED_YES == (user.getDeleted() == null ? 0 : user.getDeleted())) {
            throw new UsernameNotFoundException("用户不存在");
        }
        return new LoginUser(user);
    }

    public UserDetails loadUserById(Long userId) {
        User user = userMapper.findById(userId);
        if (user == null || CommonConstant.DELETED_YES == (user.getDeleted() == null ? 0 : user.getDeleted())) {
            throw new UsernameNotFoundException("用户不存在");
        }
        return new LoginUser(user);
    }
}
