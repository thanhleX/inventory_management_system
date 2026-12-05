package com.example.shop.application.service;

import com.example.shop.application.dto.request.PlaceOrderRequest;
import com.example.shop.application.dto.response.OrderResponse;
import com.example.shop.application.mapper.OrderMapper;
import com.example.shop.domain.entity.*;
import com.example.shop.domain.enums.NotificationType;
import com.example.shop.domain.enums.OrderStatus;
import com.example.shop.domain.exception.AppException;
import com.example.shop.domain.exception.ErrorCode;
import com.example.shop.domain.repository.*;
import com.example.shop.infrastructure.config.VNPayConfig;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Lazy;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Service
@RequiredArgsConstructor
@Slf4j
public class OrderService {
    private final OrderRepository orderRepository;
    private final OrderItemRepository orderItemRepository;
    private final CartRepository cartRepository;
    private final CartItemRepository cartItemRepository;
    private final UserRepository userRepository;
    private final PaymentMethodRepository paymentMethodRepository;
    private final AddressRepository addressRepository;
    private final ProductVariantRepository productVariantRepository;
    private final VoucherUsageRepository voucherUsageRepository;
    private final OrderMapper orderMapper;

    private final VoucherService voucherService;
    private final EmailService emailService;
    private final VNPayConfig vnPayConfig;

    @Lazy
    @Autowired
    private NotificationService notificationService;

    @Transactional
    public OrderResponse placeOrder(Long userId, PlaceOrderRequest request) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new AppException(ErrorCode.USER_NOT_FOUND));

        Cart cart = cartRepository.findByUserId(userId)
                .orElseThrow(() -> new AppException(ErrorCode.CART_NOT_FOUND));

        List<CartItem> cartItems = cartItemRepository.findByCart(cart);

        // Filter items if cartItemIds is provided
        if (request.getCartItemIds() != null && !request.getCartItemIds().isEmpty()) {
            cartItems = cartItems.stream()
                    .filter(item -> request.getCartItemIds().contains(item.getId()))
                    .toList();
        }

        if (cartItems.isEmpty()) {
            throw new AppException(ErrorCode.CART_EMPTY);
        }

        PaymentMethod paymentMethod = paymentMethodRepository.findById(request.getPaymentMethodId())
                .orElseThrow(() -> new AppException(ErrorCode.PAYMENT_METHOD_NOT_FOUND));

        Address address = addressRepository.findById(request.getAddressId())
                .orElseThrow(() -> new AppException(ErrorCode.ADDRESS_NOT_FOUND));

        if (!address.getUser().getId().equals(userId)) {
            throw new AppException(ErrorCode.FORBIDDEN);
        }

        BigDecimal totalAmount = BigDecimal.ZERO;

        Order order = Order.builder()
                .user(user)
                .orderDate(LocalDateTime.now())
                .status(request.getPaymentMethodId() == 2 ? OrderStatus.AWAIT_PAYMENT : OrderStatus.PENDING)
                .paymentMethod(paymentMethod)
                .address(address)
                .note(request.getNote())
                .build();

        order = orderRepository.save(order);

        for (CartItem cartItem : cartItems) {
            // Pessimistic Lock trên t?ng variant d? ngan ch?n overselling (race conditions)
            ProductVariant variant = productVariantRepository.findByIdWithLock(cartItem.getProductVariant().getId())
                    .orElseThrow(() -> new AppException(ErrorCode.PRODUCT_NOT_FOUND));
            
            if (!Boolean.TRUE.equals(variant.getProduct().getIsActive())) {
                throw new AppException(ErrorCode.PRODUCT_DISABLED);
            }

            if (variant.getQuantity() < cartItem.getQuantity()) {
                throw new AppException(ErrorCode.INSUFFICIENT_STOCK);
            }

            // Deduct stock
            variant.setQuantity(variant.getQuantity() - cartItem.getQuantity());
            productVariantRepository.save(variant);

            BigDecimal itemTotal = variant.getPrice().multiply(BigDecimal.valueOf(cartItem.getQuantity()));
            totalAmount = totalAmount.add(itemTotal);

            OrderItem orderItem = OrderItem.builder()
                    .order(order)
                    .productVariant(variant)
                    .productName(variant.getProduct().getName())
                    .variantAttributes(variant.getAttributesString())
                    .price(variant.getPrice())
                    .quantity(cartItem.getQuantity())
                    .totalAmount(itemTotal)
                    .build();

            orderItemRepository.save(orderItem);
        }

        order.setTotalAmount(totalAmount);

        // Handle Voucher
        BigDecimal discountAmount = BigDecimal.ZERO;
        if (request.getVoucherCode() != null && !request.getVoucherCode().isBlank()) {
            Voucher voucher = voucherService.validateVoucherForCheckout(request.getVoucherCode(), userId,
                    totalAmount.doubleValue());
            Double discountDbl = voucherService.calculateDiscount(voucher, totalAmount.doubleValue());
            discountAmount = BigDecimal.valueOf(discountDbl);

            // Record Usage
            VoucherUsage usage = VoucherUsage.builder()
                    .voucher(voucher)
                    .user(user)
                    .order(order)
                    .usedAt(LocalDateTime.now())
                    .build();
            voucherUsageRepository.save(usage);
        }

        BigDecimal finalAmount = totalAmount.subtract(discountAmount);

        order.setDiscountAmount(discountAmount);
        order.setFinalAmount(finalAmount);
        orderRepository.save(order);

        // Notify Management about new order
        notificationService.notifyManagement(
                "Đơn hàng mới",
                "Có đơn hàng mới #" + order.getId() + " từ " + user.getFullName(),
                NotificationType.ORDER);

        // Clear cart
        cartItemRepository.deleteAll(cartItems);

        List<OrderItem> savedItems = orderItemRepository.findByOrder(order);
        return orderMapper.toOrderResponse(order, savedItems.stream().map(orderMapper::toOrderItemResponse).toList());
    }

    @Transactional(readOnly = true)
    public Page<OrderResponse> getOrders(Long userId, OrderStatus status, Pageable pageable) {
        Page<Order> orders;
        if (status != null) {
            orders = orderRepository.findByUserIdAndStatus(userId, status, pageable);
        } else {
            orders = orderRepository.findByUserId(userId, pageable);
        }
        return orders.map(order -> {
            List<OrderItem> items = orderItemRepository.findByOrder(order);
            return orderMapper.toOrderResponse(order, items.stream().map(orderMapper::toOrderItemResponse).toList());
        });
    }

    @Transactional(readOnly = true)
    public OrderResponse getOrderById(Long userId, Long orderId) {
        Order order = orderRepository.findByIdAndUserId(orderId, userId)
                .orElseThrow(() -> new AppException(ErrorCode.ORDER_NOT_FOUND));
        List<OrderItem> items = orderItemRepository.findByOrder(order);
        return orderMapper.toOrderResponse(order, items.stream().map(orderMapper::toOrderItemResponse).toList());
    }

    @Transactional
    public OrderResponse cancelOrder(Long userId, Long orderId) {
        Order order = orderRepository.findByIdAndUserId(orderId, userId)
                .orElseThrow(() -> new AppException(ErrorCode.ORDER_NOT_FOUND));

        OrderStatus oldStatus = order.getStatus();

        if (oldStatus != OrderStatus.PENDING && oldStatus != OrderStatus.AWAIT_PAYMENT) {
            throw new AppException(ErrorCode.INVALID_ORDER_STATUS);
        }

        order.setStatus(OrderStatus.CANCELLED);
        orderRepository.save(order);

        // Notify Customer about cancellation
        String customerMsg = "Đơn hàng #" + orderId + " đã được hủy thành công.";
        if (order.getPaymentMethod().getId() == 2L && oldStatus != OrderStatus.AWAIT_PAYMENT) {
            customerMsg += " Hệ thống sẽ tiến hành hoàn tiền qua VNPay trong vòng 3-5 ngày làm việc.";
        }
        notificationService.createNotification(
                order.getUser().getId(),
                "Hủy đơn hàng",
                customerMsg,
                NotificationType.ORDER);

        // Notify Management about cancellation
        notificationService.notifyManagement(
                "Đơn hàng bị khách hủy",
                "Đơn hàng #" + orderId + " đã bị khách hàng " + order.getUser().getFullName() + " hủy.",
                NotificationType.ORDER);

        // Restore stock & revert voucher
        restoreStockAndVoucher(order);

        List<OrderItem> items = orderItemRepository.findByOrder(order);
        return orderMapper.toOrderResponse(order, items.stream().map(orderMapper::toOrderItemResponse).toList());
    }

    @Transactional(readOnly = true)
    public Page<OrderResponse> getAllOrders(OrderStatus status, Pageable pageable) {
        Page<Order> orders;
        if (status != null) {
            orders = orderRepository.findByStatus(status, pageable);
        } else {
            orders = orderRepository.findAll(pageable);
        }
        return orders.map(order -> {
            List<OrderItem> items = orderItemRepository.findByOrder(order);
            return orderMapper.toOrderResponse(order, items.stream().map(orderMapper::toOrderItemResponse).toList());
        });
    }

    @Transactional
    public OrderResponse updateOrderStatus(Long orderId, OrderStatus status) {
        Order order = orderRepository.findById(orderId)
                .orElseThrow(() -> new AppException(ErrorCode.ORDER_NOT_FOUND));

        OrderStatus oldStatus = order.getStatus();

        if (oldStatus == OrderStatus.CANCELLED) {
            throw new AppException(ErrorCode.INVALID_ORDER_STATUS);
        }

        if (status == OrderStatus.CANCELLED) {
            restoreStockAndVoucher(order);
        }

        order.setStatus(status);
        orderRepository.save(order);

        // Gửi notification cho customer
        String statusMsg = switch (status) {
            case CONFIRMED -> "Đơn hàng #" + orderId + " đã được xác nhận.";
            case SHIPPING -> "Đơn hàng #" + orderId + " đang được giao.";
            case COMPLETED -> "Đơn hàng #" + orderId + " đã hoàn thành.";
            case CANCELLED -> {
                String msg = "Đơn hàng #" + orderId + " đã bị hủy.";
                if (order.getPaymentMethod().getId() == 2L && oldStatus != OrderStatus.AWAIT_PAYMENT) {
                    msg += " Hệ thống sẽ tiến hành hoàn tiền qua VNPay trong vòng 3-5 ngày làm việc.";
                }
                yield msg;
            }
            default -> "Đơn hàng #" + orderId + " đã được cập nhật trạng thái.";
        };
        notificationService.createNotification(
                order.getUser().getId(),
                "Cập nhật đơn hàng",
                statusMsg,
                NotificationType.ORDER);

        if (order.getUser().getEmail() != null) {
            emailService.sendOrderStatusEmail(
                    order.getUser().getEmail(),
                    order.getUser().getFullName() != null ? order.getUser().getFullName() : order.getUser().getUsername(),
                    orderId,
                    statusMsg
            );
        }

        // Notify Management about status update
        notificationService.notifyManagement(
                "Cập nhật đơn hàng #" + orderId,
                "Trạng thái đơn hàng đã được thay đổi thành: " + status.name(),
                NotificationType.ORDER);

        List<OrderItem> items = orderItemRepository.findByOrder(order);
        return orderMapper.toOrderResponse(order, items.stream().map(orderMapper::toOrderItemResponse).toList());
    }

    /**
     * Xử lý Webhook IPN chuẩn từ VNPay server-to-server.
     */
    @Transactional
    public Map<String, String> processVnPayIpn(Map<String, String> params) {
        Map<String, String> response = new HashMap<>();

        // 1. Kiểm tra chữ ký bảo mật Checksum
        if (!vnPayConfig.verifySignature(params)) {
            log.error("VNPay IPN: Invalid Checksum for TxnRef: {}", params.get("vnp_TxnRef"));
            response.put("RspCode", "97");
            response.put("Message", "Invalid Checksum");
            return response;
        }

        // 2. Parse Order ID
        Long orderId = parseOrderId(params);
        if (orderId == null) {
            log.error("VNPay IPN: OrderId not found in TxnRef: {} or OrderInfo: {}",
                    params.get("vnp_TxnRef"), params.get("vnp_OrderInfo"));
            response.put("RspCode", "01");
            response.put("Message", "Order not Found");
            return response;
        }

        // 3. Tìm đơn hàng
        Order order = orderRepository.findById(orderId).orElse(null);
        if (order == null) {
            log.error("VNPay IPN: Order #{} does not exist", orderId);
            response.put("RspCode", "01");
            response.put("Message", "Order not Found");
            return response;
        }

        // 4. Kiểm tra số tiền
        long vnpAmount = Long.parseLong(params.get("vnp_Amount")) / 100;
        long expectedAmount = order.getFinalAmount().longValue();
        if (vnpAmount != expectedAmount) {
            log.error("VNPay IPN: Amount mismatch for order #{}. Expected: {}, Received: {}",
                    orderId, expectedAmount, vnpAmount);
            response.put("RspCode", "04");
            response.put("Message", "Invalid Amount");
            return response;
        }

        // 5. Kiểm tra trạng thái đơn
        if (order.getStatus() != OrderStatus.AWAIT_PAYMENT) {
            log.info("VNPay IPN: Order #{} already confirmed or processed. Status: {}", orderId, order.getStatus());
            response.put("RspCode", "02");
            response.put("Message", "Order already confirmed");
            return response;
        }

        String responseCode = params.get("vnp_ResponseCode");
        String transactionStatus = params.getOrDefault("vnp_TransactionStatus", "00");

        // 6. Cập nhật trạng thái
        if ("00".equals(responseCode) && "00".equals(transactionStatus)) {
            order.setStatus(OrderStatus.PENDING);
            orderRepository.save(order);

            notificationService.notifyManagement(
                    "Thanh toán VNPay thành công",
                    "Đơn hàng #" + orderId + " đã thanh toán " + vnpAmount + " VND qua VNPay thành công.",
                    NotificationType.ORDER);

            notificationService.createNotification(
                    order.getUser().getId(),
                    "Thanh toán thành công",
                    "Đơn hàng #" + orderId + " của bạn đã thanh toán VNPay thành công và đang chờ xác nhận.",
                    NotificationType.ORDER);

            log.info("VNPay IPN: Successfully confirmed payment for order #{}", orderId);
        } else {
            // Giao dịch không thành công hoặc bị khách hàng hủy
            order.setStatus(OrderStatus.CANCELLED);
            orderRepository.save(order);
            restoreStockAndVoucher(order);

            notificationService.createNotification(
                    order.getUser().getId(),
                    "Thanh toán thất bại",
                    "Giao dịch thanh toán VNPay cho đơn hàng #" + orderId + " không thành công. Đơn hàng đã tự động hủy.",
                    NotificationType.ORDER);

            log.info("VNPay IPN: Payment failed for order #{}. Reason code: {}", orderId, responseCode);
        }

        response.put("RspCode", "00");
        response.put("Message", "Confirm Success");
        return response;
    }

    /**
     * Xác thực và trả về kết quả an toàn cho Return URL từ VNPay.
     */
    @Transactional
    public OrderResponse processVnPayReturn(Map<String, String> params) {
        if (!vnPayConfig.verifySignature(params)) {
            log.error("VNPay Return: Invalid Signature");
            throw new AppException(ErrorCode.INVALID_CREDENTIALS);
        }

        Long orderId = parseOrderId(params);
        if (orderId == null) {
            throw new AppException(ErrorCode.ORDER_NOT_FOUND);
        }

        Order order = orderRepository.findById(orderId)
                .orElseThrow(() -> new AppException(ErrorCode.ORDER_NOT_FOUND));

        String responseCode = params.get("vnp_ResponseCode");

        // Nếu IPN chưa kịp chạy hoặc chạy song song
        if (order.getStatus() == OrderStatus.AWAIT_PAYMENT) {
            if ("00".equals(responseCode)) {
                order.setStatus(OrderStatus.PENDING);
                orderRepository.save(order);

                notificationService.notifyManagement(
                        "Thanh toán VNPay thành công",
                        "Đơn hàng #" + orderId + " đã thanh toán qua VNPay thành công.",
                        NotificationType.ORDER);
            } else {
                order.setStatus(OrderStatus.CANCELLED);
                orderRepository.save(order);
                restoreStockAndVoucher(order);
            }
        }

        List<OrderItem> items = orderItemRepository.findByOrder(order);
        return orderMapper.toOrderResponse(order, items.stream().map(orderMapper::toOrderItemResponse).toList());
    }

    /**
     * Tự động hủy các đơn hàng AWAIT_PAYMENT đã quá hạn (15 phút) để giải phóng tồn kho.
     */
    @Transactional
    public int cancelExpiredOrders() {
        LocalDateTime threshold = LocalDateTime.now().minusMinutes(15);
        List<Order> expiredOrders = orderRepository.findByStatusAndOrderDateBefore(OrderStatus.AWAIT_PAYMENT, threshold);

        if (expiredOrders.isEmpty()) {
            return 0;
        }

        log.info("Scheduled: Found {} expired AWAIT_PAYMENT orders to cancel", expiredOrders.size());

        for (Order order : expiredOrders) {
            try {
                order.setStatus(OrderStatus.CANCELLED);
                orderRepository.save(order);
                restoreStockAndVoucher(order);

                notificationService.createNotification(
                        order.getUser().getId(),
                        "Đơn hàng tự động hủy",
                        "Đơn hàng #" + order.getId() + " đã tự động hủy do quá hạn 15 phút thanh toán VNPay.",
                        NotificationType.ORDER);

                log.info("Cancelled expired order #{}", order.getId());
            } catch (Exception e) {
                log.error("Error cancelling expired order #{}: {}", order.getId(), e.getMessage());
            }
        }

        return expiredOrders.size();
    }

    private void restoreStockAndVoucher(Order order) {
        List<OrderItem> items = orderItemRepository.findByOrder(order);
        for (OrderItem item : items) {
            ProductVariant variant = item.getProductVariant();
            if (variant != null) {
                // Khóa Pessimistic Lock trên từng biến thể để tránh race-condition khi hoàn trả tồn kho
                ProductVariant lockedVariant = productVariantRepository.findByIdWithLock(variant.getId())
                        .orElse(variant);
                lockedVariant.setQuantity(lockedVariant.getQuantity() + item.getQuantity());
                productVariantRepository.save(lockedVariant);
            }
        }
        voucherUsageRepository.findByOrderId(order.getId()).ifPresent(voucherUsageRepository::delete);
    }

    private Long parseOrderId(Map<String, String> params) {
        String txnRef = params.get("vnp_TxnRef");
        if (txnRef != null && !txnRef.isBlank()) {
            if (txnRef.contains("_")) {
                try {
                    return Long.parseLong(txnRef.split("_")[0]);
                } catch (NumberFormatException ignored) {}
            }
            try {
                return Long.parseLong(txnRef);
            } catch (NumberFormatException ignored) {}
        }

        String orderInfo = params.get("vnp_OrderInfo");
        if (orderInfo != null && orderInfo.contains("#")) {
            try {
                String part = orderInfo.substring(orderInfo.lastIndexOf("#") + 1).trim();
                String digits = part.replaceAll("[^0-9].*$", "");
                return Long.parseLong(digits);
            } catch (Exception ignored) {}
        }
        return null;
    }

    @Transactional
    public OrderResponse confirmPayment(Long orderId) {
        Order order = orderRepository.findById(orderId)
                .orElseThrow(() -> new AppException(ErrorCode.ORDER_NOT_FOUND));

        if (order.getStatus() != OrderStatus.AWAIT_PAYMENT) {
            throw new AppException(ErrorCode.INVALID_ORDER_STATUS);
        }

        order.setStatus(OrderStatus.PENDING);
        orderRepository.save(order);

        notificationService.notifyManagement(
                "Thanh toán thành công",
                "Đơn hàng #" + orderId + " đã được thanh toán và chuyển sang trạng thái chờ xác nhận.",
                NotificationType.ORDER);

        List<OrderItem> items = orderItemRepository.findByOrder(order);
        return orderMapper.toOrderResponse(order, items.stream().map(orderMapper::toOrderItemResponse).toList());
    }
}
