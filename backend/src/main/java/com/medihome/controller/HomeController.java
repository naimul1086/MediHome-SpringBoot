package com.medihome.controller;

import com.medihome.dto.StorefrontDtos;
import com.medihome.service.HomeService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/home")
public class HomeController {

    private final HomeService homeService;

    public HomeController(HomeService homeService) {
        this.homeService = homeService;
    }

    @GetMapping
    public ResponseEntity<StorefrontDtos.HomeResponse> getHome() {
        return ResponseEntity.ok(homeService.getHomeData());
    }
}
