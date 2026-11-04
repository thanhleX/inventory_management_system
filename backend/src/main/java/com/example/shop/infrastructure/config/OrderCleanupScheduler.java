package com.example.shop.infrastructure.config;

import com.example.shop.application.service.OrderService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
@Slf4j
public class OrderCleanupScheduler {

    private final OrderService orderService;

    /**
     * Chạy mỗi phút một lần để quét và hủy các đơn hàng AWAIT_PAYMENT quá hạn 15 phút,
     * tự động giải phóng và hoàn trả số lượng hàng tồn kho cùng mã giảm giá.
     */
    @Scheduled(fixedRate = 60000)
    public void cleanupExpiredOrders() {
        try {
            int cancelledCount = orderService.cancelExpiredOrders();
            if (cancelledCount > 0) {
                log.info("OrderCleanupScheduler: Automatically cancelled {} expired AWAIT_PAYMENT order(s) and restored inventory.", cancelledCount);
            }
        } catch (Exception e) {
            log.error("OrderCleanupScheduler: Error during expired orders cleanup task", e);
        }
    }
}
