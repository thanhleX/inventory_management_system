package com.example.shop.application.service;

import com.example.shop.application.mapper.VoucherMapper;
import com.example.shop.domain.entity.User;
import com.example.shop.domain.entity.Voucher;
import com.example.shop.domain.enums.VoucherStatus;
import com.example.shop.domain.enums.VoucherType;
import com.example.shop.domain.exception.AppException;
import com.example.shop.domain.exception.ErrorCode;
import com.example.shop.domain.repository.UserRepository;
import com.example.shop.domain.repository.VoucherRepository;
import com.example.shop.domain.repository.VoucherUsageRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class VoucherServiceTest {

    @Mock
    private VoucherRepository voucherRepository;

    @Mock
    private VoucherUsageRepository voucherUsageRepository;

    @Mock
    private UserRepository userRepository;

    @Mock
    private VoucherMapper voucherMapper;

    @InjectMocks
    private VoucherService voucherService;

    private Voucher activeVoucher;
    private User testUser;

    @BeforeEach
    void setUp() {
        activeVoucher = new Voucher();
        activeVoucher.setCode("SALE20");
        activeVoucher.setType(VoucherType.PERCENT);
        activeVoucher.setValue(20.0);
        activeVoucher.setMaxDiscount(100000.0);
        activeVoucher.setMinOrderValue(200000.0);
        activeVoucher.setStartDate(LocalDateTime.now().minusDays(1));
        activeVoucher.setEndDate(LocalDateTime.now().plusDays(5));
        activeVoucher.setUsageLimit(100);
        activeVoucher.setUsagePerUser(1);
        activeVoucher.setStatus(VoucherStatus.ACTIVE);

        testUser = User.builder()
                .username("testuser")
                .email("test@example.com")
                .build();
    }

    @Test
    @DisplayName("Validate Voucher hợp lệ phải trả về Voucher")
    void validateVoucher_WhenValid_ShouldReturnVoucher() {
        when(voucherRepository.findByCode("SALE20")).thenReturn(Optional.of(activeVoucher));
        when(voucherUsageRepository.countByVoucher(activeVoucher)).thenReturn(10L);
        when(userRepository.findById(1L)).thenReturn(Optional.of(testUser));
        when(voucherUsageRepository.countByVoucherAndUser(activeVoucher, testUser)).thenReturn(0L);

        Voucher result = voucherService.validateVoucher("SALE20", 1L, 500000.0);

        assertThat(result).isNotNull();
        assertThat(result.getCode()).isEqualTo("SALE20");
    }

    @Test
    @DisplayName("Validate Voucher khi không tìm thấy mã phải ném VOUCHER_NOT_FOUND")
    void validateVoucher_WhenNotFound_ShouldThrowException() {
        when(voucherRepository.findByCode("INVALID")).thenReturn(Optional.empty());

        AppException ex = assertThrows(AppException.class, () ->
                voucherService.validateVoucher("INVALID", 1L, 500000.0));

        assertThat(ex.getErrorCode()).isEqualTo(ErrorCode.VOUCHER_NOT_FOUND);
    }

    @Test
    @DisplayName("Validate Voucher khi trạng thái INACTIVE phải ném VOUCHER_INACTIVE")
    void validateVoucher_WhenInactive_ShouldThrowException() {
        activeVoucher.setStatus(VoucherStatus.INACTIVE);
        when(voucherRepository.findByCode("SALE20")).thenReturn(Optional.of(activeVoucher));

        AppException ex = assertThrows(AppException.class, () ->
                voucherService.validateVoucher("SALE20", 1L, 500000.0));

        assertThat(ex.getErrorCode()).isEqualTo(ErrorCode.VOUCHER_INACTIVE);
    }

    @Test
    @DisplayName("Validate Voucher khi đã hết hạn phải ném VOUCHER_EXPIRED")
    void validateVoucher_WhenExpired_ShouldThrowException() {
        activeVoucher.setEndDate(LocalDateTime.now().minusDays(1));
        when(voucherRepository.findByCode("SALE20")).thenReturn(Optional.of(activeVoucher));

        AppException ex = assertThrows(AppException.class, () ->
                voucherService.validateVoucher("SALE20", 1L, 500000.0));

        assertThat(ex.getErrorCode()).isEqualTo(ErrorCode.VOUCHER_EXPIRED);
    }

    @Test
    @DisplayName("Validate Voucher khi chưa đạt giá trị đơn tối thiểu phải ném VOUCHER_MIN_ORDER_VALUE")
    void validateVoucher_WhenMinOrderValueNotMet_ShouldThrowException() {
        when(voucherRepository.findByCode("SALE20")).thenReturn(Optional.of(activeVoucher));

        AppException ex = assertThrows(AppException.class, () ->
                voucherService.validateVoucher("SALE20", 1L, 100000.0));

        assertThat(ex.getErrorCode()).isEqualTo(ErrorCode.VOUCHER_MIN_ORDER_VALUE);
    }

    @Test
    @DisplayName("Validate Voucher khi hết lượt dùng chung phải ném VOUCHER_LIMIT_EXCEEDED")
    void validateVoucher_WhenUsageLimitExceeded_ShouldThrowException() {
        when(voucherRepository.findByCode("SALE20")).thenReturn(Optional.of(activeVoucher));
        when(voucherUsageRepository.countByVoucher(activeVoucher)).thenReturn(100L);

        AppException ex = assertThrows(AppException.class, () ->
                voucherService.validateVoucher("SALE20", 1L, 500000.0));

        assertThat(ex.getErrorCode()).isEqualTo(ErrorCode.VOUCHER_LIMIT_EXCEEDED);
    }

    @Test
    @DisplayName("Validate Voucher Checkout phải gọi phương thức khóa Pessimistic Lock findByCodeWithLock")
    void validateVoucherForCheckout_ShouldCallLockMethod() {
        when(voucherRepository.findByCodeWithLock("SALE20")).thenReturn(Optional.of(activeVoucher));
        when(voucherUsageRepository.countByVoucher(activeVoucher)).thenReturn(5L);
        when(userRepository.findById(1L)).thenReturn(Optional.of(testUser));
        when(voucherUsageRepository.countByVoucherAndUser(activeVoucher, testUser)).thenReturn(0L);

        Voucher result = voucherService.validateVoucherForCheckout("SALE20", 1L, 500000.0);

        assertThat(result).isNotNull();
        verify(voucherRepository, times(1)).findByCodeWithLock("SALE20");
    }

    @Test
    @DisplayName("Tính tiền giảm giá theo phần trăm và không vượt mức tối đa maxDiscount")
    void calculateDiscount_PercentType_ShouldCapAtMaxDiscount() {
        Double discount = voucherService.calculateDiscount(activeVoucher, 1000000.0);
        assertThat(discount).isEqualTo(100000.0);

        Double discountNormal = voucherService.calculateDiscount(activeVoucher, 300000.0);
        assertThat(discountNormal).isEqualTo(60000.0);
    }

    @Test
    @DisplayName("Tính tiền giảm giá số tiền cố định FIXED")
    void calculateDiscount_FixedType_ShouldReturnFixedAmount() {
        Voucher fixedVoucher = new Voucher();
        fixedVoucher.setType(VoucherType.FIXED);
        fixedVoucher.setValue(50000.0);

        Double discount = voucherService.calculateDiscount(fixedVoucher, 500000.0);
        assertThat(discount).isEqualTo(50000.0);
    }
}
