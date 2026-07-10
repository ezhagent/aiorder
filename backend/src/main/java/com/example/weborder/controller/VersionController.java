package com.example.weborder.controller;

import com.example.weborder.common.Result;
import java.util.Map;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Public build marker so a deployment can be verified with one curl.
 * Bump RELEASE whenever a fix must be provably deployed
 * ("curl localhost:8080/api/version").
 */
@RestController
public class VersionController {

    public static final String RELEASE = "2026-07-10.6-review-researcher";

    @GetMapping("/api/version")
    public Result<Map<String, String>> version() {
        return Result.success(Map.of("release", RELEASE));
    }
}
