package com.example.weborder.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import java.time.LocalDateTime;
import lombok.Data;

@Data
@TableName("agent_context_product")
public class AgentContextProduct {

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long sessionId;

    private Long productId;

    /** PRODUCT_DETAIL / PRODUCT_CARD / CART / ORDER / FAVORITES */
    private String sourcePage;

    private Integer pinned;

    private LocalDateTime createTime;
}
