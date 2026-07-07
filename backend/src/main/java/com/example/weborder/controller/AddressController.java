package com.example.weborder.controller;

import cn.dev33.satoken.stp.StpUtil;
import com.example.weborder.common.Result;
import com.example.weborder.dto.AddressDTO;
import com.example.weborder.entity.Address;
import com.example.weborder.service.AddressService;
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
@RequestMapping("/api/addresses")
@RequiredArgsConstructor
public class AddressController {

    private final AddressService addressService;

    @GetMapping
    public Result<List<Address>> list() {
        return Result.success(addressService.list(StpUtil.getLoginIdAsLong()));
    }

    @PostMapping
    public Result<Address> create(@Valid @RequestBody AddressDTO dto) {
        return Result.success(addressService.create(StpUtil.getLoginIdAsLong(), dto));
    }

    @PutMapping("/{id}")
    public Result<Address> update(@PathVariable Long id, @Valid @RequestBody AddressDTO dto) {
        return Result.success(addressService.update(StpUtil.getLoginIdAsLong(), id, dto));
    }

    @DeleteMapping("/{id}")
    public Result<Void> delete(@PathVariable Long id) {
        addressService.delete(StpUtil.getLoginIdAsLong(), id);
        return Result.success();
    }

    @PutMapping("/{id}/default")
    public Result<Void> setDefault(@PathVariable Long id) {
        addressService.setDefault(StpUtil.getLoginIdAsLong(), id);
        return Result.success();
    }
}
