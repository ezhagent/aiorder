package com.example.weborder.controller.admin;

import cn.dev33.satoken.annotation.SaCheckRole;
import com.example.weborder.common.Result;
import com.example.weborder.service.DashboardService;
import com.example.weborder.vo.DashboardVO;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/admin/dashboard")
@RequiredArgsConstructor
@SaCheckRole("ADMIN")
public class AdminDashboardController {

    private final DashboardService dashboardService;

    @GetMapping
    public Result<DashboardVO> statistics() {
        return Result.success(dashboardService.statistics());
    }
}
