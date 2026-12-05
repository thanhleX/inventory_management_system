package com.example.shop.api.controller;

import com.example.shop.application.dto.common.ApiResponse;
import com.example.shop.application.dto.common.PageResponse;
import com.example.shop.application.dto.response.ProductResponse;
import com.example.shop.application.service.WishlistService;
import com.example.shop.infrastructure.security.CustomUserDetails;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/wishlist")
@RequiredArgsConstructor
@Tag(name = "Wishlist", description = "Wishlist / Favorite Product APIs")
public class WishlistController {

    private final WishlistService wishlistService;

    @PostMapping("/toggle/{productId}")
    @Operation(summary = "Thêm hoặc xóa sản phẩm khỏi Wishlist")
    public ResponseEntity<ApiResponse<Map<String, Object>>> toggleWishlist(
            @AuthenticationPrincipal CustomUserDetails userDetails,
            @PathVariable Long productId) {
        boolean added = wishlistService.toggleWishlist(userDetails.getId(), productId);
        String message = added ? "Đã thêm vào danh sách yêu thích" : "Đã xóa khỏi danh sách yêu thích";
        return ResponseEntity.ok(ApiResponse.success(Map.of("isWishlisted", added, "productId", productId), message));
    }

    @GetMapping("/ids")
    @Operation(summary = "Lấy danh sách ID sản phẩm người dùng đã yêu thích")
    public ResponseEntity<ApiResponse<List<Long>>> getWishlistProductIds(
            @AuthenticationPrincipal CustomUserDetails userDetails) {
        List<Long> ids = wishlistService.getWishlistProductIds(userDetails.getId());
        return ResponseEntity.ok(ApiResponse.success(ids, "Lấy danh sách ID yêu thích thành công"));
    }

    @GetMapping
    @Operation(summary = "Lấy danh sách sản phẩm trong Wishlist (có phân trang)")
    public ResponseEntity<ApiResponse<PageResponse<ProductResponse>>> getWishlist(
            @AuthenticationPrincipal CustomUserDetails userDetails,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size) {
        Pageable pageable = PageRequest.of(page, size);
        PageResponse<ProductResponse> response = wishlistService.getWishlistProducts(userDetails.getId(), pageable);
        return ResponseEntity.ok(ApiResponse.success(response, "Lấy danh sách yêu thích thành công"));
    }

    @DeleteMapping("/{productId}")
    @Operation(summary = "Xóa sản phẩm khỏi Wishlist")
    public ResponseEntity<ApiResponse<Void>> removeFromWishlist(
            @AuthenticationPrincipal CustomUserDetails userDetails,
            @PathVariable Long productId) {
        wishlistService.removeFromWishlist(userDetails.getId(), productId);
        return ResponseEntity.ok(ApiResponse.success(null, "Đã xóa khỏi danh sách yêu thích"));
    }
}
