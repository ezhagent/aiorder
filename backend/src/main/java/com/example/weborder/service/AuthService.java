package com.example.weborder.service;

import com.example.weborder.dto.LoginDTO;
import com.example.weborder.dto.RegisterDTO;
import com.example.weborder.vo.LoginVO;

public interface AuthService {

    void register(RegisterDTO dto);

    LoginVO login(LoginDTO dto);

    void logout();
}
