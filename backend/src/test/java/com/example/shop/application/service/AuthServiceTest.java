package com.example.shop.application.service;

import com.example.shop.application.dto.request.LoginRequest;
import com.example.shop.application.dto.request.RefreshTokenRequest;
import com.example.shop.application.dto.request.RegisterRequest;
import com.example.shop.application.dto.response.AuthResponse;
import com.example.shop.domain.entity.RefreshToken;
import com.example.shop.domain.entity.Role;
import com.example.shop.domain.entity.User;
import com.example.shop.domain.exception.AppException;
import com.example.shop.domain.exception.ErrorCode;
import com.example.shop.domain.repository.CartRepository;
import com.example.shop.domain.repository.RoleRepository;
import com.example.shop.domain.repository.UserRepository;
import com.example.shop.infrastructure.security.JwtTokenProvider;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.Optional;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AuthServiceTest {

    @Mock
    private AuthenticationManager authenticationManager;
    @Mock
    private UserRepository userRepository;
    @Mock
    private RoleRepository roleRepository;
    @Mock
    private PasswordEncoder passwordEncoder;
    @Mock
    private JwtTokenProvider tokenProvider;
    @Mock
    private CartRepository cartRepository;
    @Mock
    private RefreshTokenService refreshTokenService;

    @InjectMocks
    private AuthService authService;

    private User testUser;
    private Role customerRole;

    @BeforeEach
    void setUp() {
        customerRole = new Role();
        customerRole.setId(2L);
        customerRole.setName("CUSTOMER");

        testUser = User.builder()
                .username("thanhle")
                .email("thanh@example.com")
                .fullName("Le Viet Thanh")
                .password("encoded_pass")
                .isActive(true)
                .roles(Set.of(customerRole))
                .build();
        testUser.setId(1L);
    }

    @Test
    @DisplayName("Đăng nhập thành công trả về AuthResponse chứa Access Token và Refresh Token")
    void login_WhenValidCredentials_ShouldReturnAuthResponseWithTokens() {
        LoginRequest request = new LoginRequest();
        request.setUsername("thanhle");
        request.setPassword("password123");

        Authentication auth = mock(Authentication.class);
        when(auth.getName()).thenReturn("thanhle");
        when(authenticationManager.authenticate(any(UsernamePasswordAuthenticationToken.class))).thenReturn(auth);
        when(userRepository.findByUsername("thanhle")).thenReturn(Optional.of(testUser));
        when(tokenProvider.generateToken(auth)).thenReturn("mock_access_token");

        RefreshToken mockRefreshToken = RefreshToken.builder().token("mock_refresh_token").build();
        when(refreshTokenService.createRefreshToken(testUser)).thenReturn(mockRefreshToken);

        AuthResponse response = authService.login(request);

        assertThat(response).isNotNull();
        assertThat(response.getToken()).isEqualTo("mock_access_token");
        assertThat(response.getRefreshToken()).isEqualTo("mock_refresh_token");
        assertThat(response.getUsername()).isEqualTo("thanhle");
    }

    @Test
    @DisplayName("Đăng ký với username đã tồn tại phải ném DUPLICATE_USERNAME")
    void register_WhenDuplicateUsername_ShouldThrowException() {
        RegisterRequest request = new RegisterRequest();
        request.setUsername("thanhle");
        request.setEmail("new@example.com");
        request.setPassword("123456");
        request.setConfirmPassword("123456");

        when(userRepository.existsByUsername("thanhle")).thenReturn(true);

        AppException ex = assertThrows(AppException.class, () ->
                authService.register(request));

        assertThat(ex.getErrorCode()).isEqualTo(ErrorCode.DUPLICATE_USERNAME);
    }

    @Test
    @DisplayName("Đăng ký với confirm password không khớp phải ném CONFIRM_PASSWORD_NOT_MATCH")
    void register_WhenPasswordMismatch_ShouldThrowException() {
        RegisterRequest request = new RegisterRequest();
        request.setUsername("newuser");
        request.setEmail("new@example.com");
        request.setPassword("123456");
        request.setConfirmPassword("654321"); // không khớp

        when(userRepository.existsByUsername("newuser")).thenReturn(false);
        when(userRepository.existsByEmail("new@example.com")).thenReturn(false);

        AppException ex = assertThrows(AppException.class, () ->
                authService.register(request));

        assertThat(ex.getErrorCode()).isEqualTo(ErrorCode.CONFIRM_PASSWORD_NOT_MATCH);
    }

    @Test
    @DisplayName("Làm mới token thành công gọi refreshTokenService.rotateRefreshToken")
    void refreshToken_ShouldRotateTokensSuccessfully() {
        RefreshTokenRequest request = new RefreshTokenRequest("valid_refresh_token");
        AuthResponse mockResponse = AuthResponse.builder()
                .token("new_access_token")
                .refreshToken("new_refresh_token")
                .build();

        when(refreshTokenService.rotateRefreshToken(request)).thenReturn(mockResponse);

        AuthResponse result = authService.refreshToken(request);

        assertThat(result).isNotNull();
        assertThat(result.getToken()).isEqualTo("new_access_token");
        assertThat(result.getRefreshToken()).isEqualTo("new_refresh_token");
        verify(refreshTokenService, times(1)).rotateRefreshToken(request);
    }
}
