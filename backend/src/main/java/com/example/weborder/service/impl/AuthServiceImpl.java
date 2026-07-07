package com.example.weborder.service.impl;

import cn.dev33.satoken.stp.StpUtil;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.example.weborder.dto.LoginDTO;
import com.example.weborder.dto.RegisterDTO;
import com.example.weborder.entity.User;
import com.example.weborder.enums.UserRole;
import com.example.weborder.enums.UserStatus;
import com.example.weborder.exception.BusinessException;
import com.example.weborder.mapper.UserMapper;
import com.example.weborder.service.AuthService;
import com.example.weborder.vo.LoginVO;
import com.example.weborder.vo.UserVO;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

@Service
@RequiredArgsConstructor
public class AuthServiceImpl implements AuthService {

    private final UserMapper userMapper;
    private final BCryptPasswordEncoder passwordEncoder;

    @Override
    public void register(RegisterDTO dto) {
        Long count = userMapper.selectCount(
                new LambdaQueryWrapper<User>().eq(User::getUsername, dto.getUsername()));
        if (count > 0) {
            throw new BusinessException("username already exists");
        }
        User user = new User();
        user.setUsername(dto.getUsername());
        user.setPassword(passwordEncoder.encode(dto.getPassword()));
        user.setNickname(StringUtils.hasText(dto.getNickname()) ? dto.getNickname() : dto.getUsername());
        user.setRole(UserRole.USER);
        user.setStatus(UserStatus.ENABLED);
        userMapper.insert(user);
    }

    @Override
    public LoginVO login(LoginDTO dto) {
        User user = userMapper.selectOne(
                new LambdaQueryWrapper<User>().eq(User::getUsername, dto.getUsername()));
        if (user == null || !passwordEncoder.matches(dto.getPassword(), user.getPassword())) {
            throw new BusinessException("incorrect username or password");
        }
        if (user.getStatus() == UserStatus.DISABLED) {
            throw new BusinessException("this account has been disabled");
        }
        StpUtil.login(user.getId());
        return new LoginVO(StpUtil.getTokenName(), StpUtil.getTokenValue(), UserVO.from(user));
    }

    @Override
    public void logout() {
        StpUtil.logout();
    }
}
