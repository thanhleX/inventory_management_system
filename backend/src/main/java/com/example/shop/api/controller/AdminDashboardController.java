package com.example.shop.api.controller;

import com.example.shop.application.dto.common.ApiResponse;
import com.example.shop.application.dto.response.DashboardStatsResponse;
import com.example.shop.application.service.DashboardService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

@RestController
@RequiredArgsConstructor
@Tag(name = "Admin Dashboard", description = "Admin Dashboard APIs")
public class AdminDashboardController {

    private final DashboardService dashboardService;

    @GetMapping("/api/admin/dashboard")
    @PreAuthorize("hasAuthority('order:read') or hasAuthority('product:read')")
    @Operation(summary = "Get admin dashboard stats (Admin)")
    public ResponseEntity<ApiResponse<DashboardStatsResponse>> getDashboard() {
        return ResponseEntity.ok(ApiResponse.success(dashboardService.getStats(), "Lấy thông số Dashboard thành công"));
    }

    @GetMapping("/api/admin/dashboard/export-revenue")
    @PreAuthorize("hasAuthority('order:read')")
    @Operation(summary = "Xuất báo cáo doanh thu Excel/CSV")
    public ResponseEntity<byte[]> exportRevenue() {
        byte[] csvData = dashboardService.exportRevenueCsv();
        String filename = "Bao_Cao_Doanh_Thu_VietTech_" + DateTimeFormatter.ofPattern("yyyyMMdd_HHmm").format(LocalDateTime.now()) + ".csv";

        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.parseMediaType("text/csv; charset=UTF-8"));
        headers.setContentDisposition(ContentDisposition.attachment().filename(filename, StandardCharsets.UTF_8).build());

        return new ResponseEntity<>(csvData, headers, HttpStatus.OK);
    }
}
