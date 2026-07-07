package com.example.weborder.vo;

import java.time.LocalDateTime;
import lombok.Data;

@Data
public class ReviewVO {

    private Long id;
    private Long userId;
    /** reviewer display name */
    private String nickname;
    private String avatar;
    private Long productId;
    /** filled for the admin console */
    private String productName;
    private Long orderId;
    private Integer rating;
    private String content;
    private Integer status;
    private LocalDateTime createTime;
}
