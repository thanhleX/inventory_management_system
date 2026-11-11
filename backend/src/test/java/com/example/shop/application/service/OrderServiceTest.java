package com.example.shop.application.service;

import com.example.shop.application.dto.request.PlaceOrderRequest;
import com.example.shop.application.dto.response.OrderResponse;
import com.example.shop.application.mapper.OrderMapper;
import com.example.shop.domain.entity.*;
import com.example.shop.domain.enums.OrderStatus;
import com.example.shop.domain.exception.AppException;
import com.example.shop.domain.exception.ErrorCode;
import com.example.shop.domain.repository.*;
import com.example.shop.infrastructure.config.VNPayConfig;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class OrderServiceTest {

    @Mock
    private OrderRepository orderRepository;
    @Mock
    private OrderItemRepository orderItemRepository;
    @Mock
    private CartRepository cartRepository;
    @Mock
    private CartItemRepository cartItemRepository;
    @Mock
    private UserRepository userRepository;
    @Mock
    private PaymentMethodRepository paymentMethodRepository;
    @Mock
    private AddressRepository addressRepository;
    @Mock
    private ProductVariantRepository productVariantRepository;
    @Mock
    private VoucherUsageRepository voucherUsageRepository;
    @Mock
    private OrderMapper orderMapper;
    @Mock
    private VoucherService voucherService;
    @Mock
    private EmailService emailService;
    @Mock
    private NotificationService notificationService;
    @Mock
    private VNPayConfig vnPayConfig;

    @InjectMocks
    private OrderService orderService;

    private User testUser;
    private Address testAddress;
    private PaymentMethod testPaymentMethod;
    private Cart testCart;
    private Product testProduct;
    private ProductVariant testVariant;
    private CartItem testCartItem;

    @BeforeEach
    void setUp() {
        org.springframework.test.util.ReflectionTestUtils.setField(orderService, "notificationService", notificationService);
        testUser = User.builder().fullName("Test User").username("testuser").build();
        testUser.setId(1L);

        testAddress = Address.builder().user(testUser).fullAddress("123 Ha Noi").phone("0912345678").build();
        testAddress.setId(10L);

        testPaymentMethod = new PaymentMethod();
        testPaymentMethod.setId(1L);
        testPaymentMethod.setName("COD");

        testCart = Cart.builder().user(testUser).build();
        testCart.setId(100L);

        testProduct = Product.builder().name("Laptop Dell XPS").isActive(true).build();
        testProduct.setId(20L);

        testVariant = ProductVariant.builder()
                .product(testProduct)
                .sku("DELL-XPS-16GB")
                .price(BigDecimal.valueOf(25000000))
                .quantity(5)
                .isActive(true)
                .build();
        testVariant.setId(201L);

        testCartItem = CartItem.builder()
                .cart(testCart)
                .productVariant(testVariant)
                .quantity(2)
                .build();
        testCartItem.setId(301L);
    }

    @Test
    @DisplayName("Äáº·t hÃ ng khi tá»“n kho khÃ´ng Ä‘á»§ pháº£i nÃ©m INSUFFICIENT_STOCK")
    void placeOrder_WhenStockInsufficient_ShouldThrowException() {
        PlaceOrderRequest request = new PlaceOrderRequest();
        request.setPaymentMethodId(1L);
        request.setAddressId(10L);

        when(userRepository.findById(1L)).thenReturn(Optional.of(testUser));
        when(cartRepository.findByUserId(1L)).thenReturn(Optional.of(testCart));
        when(cartItemRepository.findByCart(testCart)).thenReturn(List.of(testCartItem));
        when(paymentMethodRepository.findById(1L)).thenReturn(Optional.of(testPaymentMethod));
        when(addressRepository.findById(10L)).thenReturn(Optional.of(testAddress));
        when(orderRepository.save(any(Order.class))).thenAnswer(invocation -> {
            Order o = invocation.getArgument(0);
            o.setId(999L);
            return o;
        });

        // Variant chá»‰ cÃ²n 1 cÃ¡i trong khi cartItem Ä‘Ã²i 2 cÃ¡i
        testVariant.setQuantity(1);
        when(productVariantRepository.findByIdWithLock(201L)).thenReturn(Optional.of(testVariant));

        AppException ex = assertThrows(AppException.class, () ->
                orderService.placeOrder(1L, request));

        assertThat(ex.getErrorCode()).isEqualTo(ErrorCode.INSUFFICIENT_STOCK);
    }

    @Test
    @DisplayName("Äáº·t hÃ ng thÃ nh cÃ´ng pháº£i trá»« tá»“n kho tÆ°Æ¡ng á»©ng vÃ  xÃ³a giá» hÃ ng")
    void placeOrder_WhenSuccess_ShouldDeductStockAndSaveOrder() {
        PlaceOrderRequest request = new PlaceOrderRequest();
        request.setPaymentMethodId(1L);
        request.setAddressId(10L);

        when(userRepository.findById(1L)).thenReturn(Optional.of(testUser));
        when(cartRepository.findByUserId(1L)).thenReturn(Optional.of(testCart));
        when(cartItemRepository.findByCart(testCart)).thenReturn(List.of(testCartItem));
        when(paymentMethodRepository.findById(1L)).thenReturn(Optional.of(testPaymentMethod));
        when(addressRepository.findById(10L)).thenReturn(Optional.of(testAddress));
        when(orderRepository.save(any(Order.class))).thenAnswer(invocation -> {
            Order o = invocation.getArgument(0);
            o.setId(999L);
            return o;
        });

        testVariant.setQuantity(5);
        when(productVariantRepository.findByIdWithLock(201L)).thenReturn(Optional.of(testVariant));
        when(orderMapper.toOrderResponse(any(Order.class), anyList())).thenReturn(OrderResponse.builder().id(999L).build());

        OrderResponse response = orderService.placeOrder(1L, request);

        assertThat(response).isNotNull();
        // Kiá»ƒm tra tá»“n kho Ä‘Ã£ bá»‹ trá»«: 5 - 2 = 3
        assertThat(testVariant.getQuantity()).isEqualTo(3);
        verify(productVariantRepository, times(1)).save(testVariant);
        verify(cartItemRepository, times(1)).deleteAll(anyList());
    }

    @Test
    @DisplayName("Há»§y Ä‘Æ¡n hÃ ng PENDING pháº£i hoÃ n láº¡i sá»‘ lÆ°á»£ng tá»“n kho")
    void cancelOrder_WhenPending_ShouldRestoreStock() {
        Order order = Order.builder()
                .user(testUser)
                .status(OrderStatus.PENDING)
                .paymentMethod(testPaymentMethod)
                .build();
        order.setId(888L);

        OrderItem orderItem = OrderItem.builder()
                .order(order)
                .productVariant(testVariant)
                .quantity(2)
                .build();

        testVariant.setQuantity(3); // Tá»“n kho hiá»‡n táº¡i lÃ  3

        when(orderRepository.findByIdAndUserId(888L, 1L)).thenReturn(Optional.of(order));
        when(orderItemRepository.findByOrder(order)).thenReturn(List.of(orderItem));
        when(voucherUsageRepository.findByOrderId(888L)).thenReturn(Optional.empty());
        when(orderMapper.toOrderResponse(any(Order.class), anyList())).thenReturn(OrderResponse.builder().id(888L).status(OrderStatus.CANCELLED.name()).build());

        OrderResponse result = orderService.cancelOrder(1L, 888L);

        assertThat(result.getStatus()).isEqualTo(OrderStatus.CANCELLED.name());
        // Kiá»ƒm tra tá»“n kho Ä‘Æ°á»£c hoÃ n tráº£: 3 + 2 = 5
        assertThat(testVariant.getQuantity()).isEqualTo(5);
        verify(productVariantRepository, times(1)).save(testVariant);
    }

    @Test
    @DisplayName("cancelExpiredOrders tá»± Ä‘á»™ng há»§y cÃ¡c Ä‘Æ¡n AWAIT_PAYMENT quÃ¡ 15 phÃºt")
    void cancelExpiredOrders_ShouldCancelOrdersAndRestoreStock() {
        Order expiredOrder = Order.builder()
                .user(testUser)
                .status(OrderStatus.AWAIT_PAYMENT)
                .orderDate(LocalDateTime.now().minusMinutes(20))
                .build();
        expiredOrder.setId(777L);

        OrderItem orderItem = OrderItem.builder()
                .order(expiredOrder)
                .productVariant(testVariant)
                .quantity(1)
                .build();

        testVariant.setQuantity(2);

        when(orderRepository.findByStatusAndOrderDateBefore(eq(OrderStatus.AWAIT_PAYMENT), any(LocalDateTime.class)))
                .thenReturn(List.of(expiredOrder));
        when(orderItemRepository.findByOrder(expiredOrder)).thenReturn(List.of(orderItem));
        when(voucherUsageRepository.findByOrderId(777L)).thenReturn(Optional.empty());

        int count = orderService.cancelExpiredOrders();

        assertThat(count).isEqualTo(1);
        assertThat(expiredOrder.getStatus()).isEqualTo(OrderStatus.CANCELLED);
        assertThat(testVariant.getQuantity()).isEqualTo(3); // 2 + 1 = 3
        verify(orderRepository, times(1)).save(expiredOrder);
    }
}
