package com.example.weborder.controller;

import cn.dev33.satoken.stp.StpUtil;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.example.weborder.common.Result;
import com.example.weborder.dto.OrderCreateDTO;
import com.example.weborder.service.OrderService;
import com.example.weborder.vo.OrderVO;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/orders")
@RequiredArgsConstructor
public class OrderController {

    private final OrderService orderService;

    @PostMapping
    public Result<OrderVO> create(@Valid @RequestBody OrderCreateDTO dto) {
        return Result.success(orderService.create(StpUtil.getLoginIdAsLong(), dto.getAddressId()));
    }

    @GetMapping
    public Result<Page<OrderVO>> list(@RequestParam(defaultValue = "1") int page,
                                      @RequestParam(defaultValue = "5") int size,
                                      @RequestParam(required = false) String status) {
        return Result.success(orderService.page(StpUtil.getLoginIdAsLong(), page, size, status));
    }

    @GetMapping("/{id}")
    public Result<OrderVO> detail(@PathVariable Long id) {
        return Result.success(orderService.detail(StpUtil.getLoginIdAsLong(), id));
    }

    /** Simulated payment: PENDING_PAYMENT -> PENDING_SHIPMENT. */
    @PostMapping("/{id}/pay")
    public Result<Void> pay(@PathVariable Long id) {
        orderService.pay(StpUtil.getLoginIdAsLong(), id);
        return Result.success();
    }

    @PostMapping("/{id}/cancel")
    public Result<Void> cancel(@PathVariable Long id) {
        orderService.cancel(StpUtil.getLoginIdAsLong(), id);
        return Result.success();
    }

    @PostMapping("/{id}/confirm")
    public Result<Void> confirm(@PathVariable Long id) {
        orderService.confirmReceipt(StpUtil.getLoginIdAsLong(), id);
        return Result.success();
    }
}
