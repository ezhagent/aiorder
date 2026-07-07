package com.example.weborder.vo;

import com.example.weborder.entity.User;
import com.example.weborder.enums.UserRole;
import com.example.weborder.enums.UserStatus;
import java.time.LocalDateTime;
import lombok.Data;
import org.springframework.beans.BeanUtils;

/** User information without the password hash. */
@Data
public class UserVO {

    private Long id;
    private String username;
    private String nickname;
    private String phone;
    private String avatar;
    private UserRole role;
    private UserStatus status;
    private LocalDateTime createTime;

    public static UserVO from(User user) {
        UserVO vo = new UserVO();
        BeanUtils.copyProperties(user, vo);
        return vo;
    }
}
