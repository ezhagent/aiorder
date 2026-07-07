package com.example.weborder.controller;

import cn.dev33.satoken.stp.StpUtil;
import com.example.weborder.common.Result;
import com.example.weborder.dto.CartAddDTO;
import com.example.weborder.dto.CartUpdateDTO;
import com.example.weborder.dto.SelectedDTO;
import com.example.weborder.service.CartService;
import com.example.weborder.vo.CartItemVO;
import jakarta.validation.Valid;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/cart")
@RequiredArgsConstructor
public class CartController {

    private final CartService cartService;

    @GetMapping
    public Result<List<CartItemVO>> list() {
        return Result.success(cartService.list(StpUtil.getLoginIdAsLong()));
    }

    @PostMapping
    public Result<Void> add(@Valid @RequestBody CartAddDTO dto) {
        cartService.add(StpUtil.getLoginIdAsLong(), dto);
        return Result.success();
    }

    @PutMapping("/{id}")
    public Result<Void> updateQuantity(@PathVariable Long id, @Valid @RequestBody CartUpdateDTO dto) {
        cartService.updateQuantity(StpUtil.getLoginIdAsLong(), id, dto.getQuantity());
        return Result.success();
    }

    @DeleteMapping("/{id}")
    public Result<Void> remove(@PathVariable Long id) {
        cartService.remove(StpUtil.getLoginIdAsLong(), id);
        return Result.success();
    }

    @PutMapping("/{id}/selected")
    public Result<Void> updateSelected(@PathVariable Long id, @Valid @RequestBody SelectedDTO dto) {
        cartService.updateSelected(StpUtil.getLoginIdAsLong(), id, dto.getSelected());
        return Result.success();
    }
}
