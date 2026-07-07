package com.example.weborder.service.impl;

import cn.dev33.satoken.stp.StpUtil;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.example.weborder.dto.UpdateProfileDTO;
import com.example.weborder.entity.User;
import com.example.weborder.enums.UserRole;
import com.example.weborder.enums.UserStatus;
import com.example.weborder.exception.BusinessException;
import com.example.weborder.mapper.UserMapper;
import com.example.weborder.service.UserService;
import com.example.weborder.vo.UserVO;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

@Service
@RequiredArgsConstructor
public class UserServiceImpl implements UserService {

    private final UserMapper userMapper;

    @Override
    public UserVO getProfile(Long userId) {
        User user = userMapper.selectById(userId);
        if (user == null) {
            throw new BusinessException("user not found");
        }
        return UserVO.from(user);
    }

    @Override
    public UserVO updateProfile(Long userId, UpdateProfileDTO dto) {
        User user = userMapper.selectById(userId);
        if (user == null) {
            throw new BusinessException("user not found");
        }
        if (StringUtils.hasText(dto.getNickname())) {
            user.setNickname(dto.getNickname());
        }
        user.setPhone(dto.getPhone());
        user.setAvatar(dto.getAvatar());
        userMapper.updateById(user);
        return UserVO.from(user);
    }

    @Override
    public Page<UserVO> adminPage(int page, int size, String keyword) {
        LambdaQueryWrapper<User> wrapper = new LambdaQueryWrapper<User>()
                .like(StringUtils.hasText(keyword), User::getUsername, keyword)
                .orderByDesc(User::getId);
        Page<User> userPage = userMapper.selectPage(new Page<>(page, size), wrapper);
        Page<UserVO> voPage = new Page<>(userPage.getCurrent(), userPage.getSize(), userPage.getTotal());
        voPage.setRecords(userPage.getRecords().stream().map(UserVO::from).toList());
        return voPage;
    }

    @Override
    public void updateStatus(Long userId, int status) {
        User user = userMapper.selectById(userId);
        if (user == null) {
            throw new BusinessException("user not found");
        }
        if (user.getRole() == UserRole.ADMIN) {
            throw new BusinessException("administrator accounts cannot be disabled");
        }
        user.setStatus(status == 1 ? UserStatus.ENABLED : UserStatus.DISABLED);
        userMapper.updateById(user);
        if (user.getStatus() == UserStatus.DISABLED) {
            // kick the user out immediately when disabled
            StpUtil.logout(userId);
        }
    }
}
