package com.example.weborder.service;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.example.weborder.dto.UpdateProfileDTO;
import com.example.weborder.vo.UserVO;

public interface UserService {

    UserVO getProfile(Long userId);

    UserVO updateProfile(Long userId, UpdateProfileDTO dto);

    Page<UserVO> adminPage(int page, int size, String keyword);

    void updateStatus(Long userId, int status);
}
