package com.example.shop.application.service;

import com.example.shop.application.dto.response.DashboardStatsResponse;
import com.example.shop.application.dto.response.RevenueChartData;
import com.example.shop.domain.entity.Order;
import com.example.shop.domain.enums.OrderStatus;
import com.example.shop.domain.repository.OrderRepository;
import com.example.shop.domain.repository.ProductRepository;
import com.example.shop.domain.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.io.ByteArrayOutputStream;
import java.io.OutputStreamWriter;
import java.io.PrintWriter;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class DashboardService {

    private final OrderRepository orderRepository;
    private final UserRepository userRepository;
    private final ProductRepository productRepository;

    @Transactional(readOnly = true)
    public DashboardStatsResponse getStats() {
        long totalOrders = orderRepository.count();
        long totalUsers = userRepository.countByRoles_Name("CUSTOMER");
        long totalProducts = productRepository.count();

        // 1. Tổng doanh thu (tất cả COMPLETED)
        List<Order> allCompletedOrders = orderRepository.findAll().stream()
                .filter(o -> o.getStatus() == OrderStatus.COMPLETED)
                .collect(Collectors.toList());

        BigDecimal totalRevenue = allCompletedOrders.stream()
                .filter(o -> o.getFinalAmount() != null)
                .map(Order::getFinalAmount)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        // 2. Tính dữ liệu biểu đồ
        List<RevenueChartData> weeklyRevenue = calculateWeeklyRevenue(allCompletedOrders);
        List<RevenueChartData> monthlyRevenue = calculateMonthlyRevenue(allCompletedOrders);

        return DashboardStatsResponse.builder()
                .totalOrders(totalOrders)
                .totalRevenue(totalRevenue)
                .totalUsers(totalUsers)
                .totalProducts(totalProducts)
                .weeklyRevenue(weeklyRevenue)
                .monthlyRevenue(monthlyRevenue)
                .build();
    }

    private List<RevenueChartData> calculateWeeklyRevenue(List<Order> orders) {
        Map<String, BigDecimal> dailyMap = new LinkedHashMap<>();
        DateTimeFormatter formatter = DateTimeFormatter.ofPattern("dd/MM");
        LocalDateTime now = LocalDateTime.now();

        // Khởi tạo 7 ngày gần nhất với giá trị 0
        for (int i = 6; i >= 0; i--) {
            String label = now.minusDays(i).format(formatter);
            dailyMap.put(label, BigDecimal.ZERO);
        }

        // Điền dữ liệu
        for (Order order : orders) {
            if (order.getOrderDate() == null) continue;
            String label = order.getOrderDate().format(formatter);
            if (dailyMap.containsKey(label)) {
                BigDecimal current = dailyMap.get(label);
                BigDecimal orderAmount = order.getFinalAmount() != null ? order.getFinalAmount() : BigDecimal.ZERO;
                dailyMap.put(label, current.add(orderAmount));
            }
        }

        return dailyMap.entrySet().stream()
                .map(e -> new RevenueChartData(e.getKey(), e.getValue()))
                .collect(Collectors.toList());
    }

    private List<RevenueChartData> calculateMonthlyRevenue(List<Order> orders) {
        Map<String, BigDecimal> monthlyMap = new LinkedHashMap<>();
        DateTimeFormatter formatter = DateTimeFormatter.ofPattern("MM/yyyy");
        LocalDateTime now = LocalDateTime.now();

        // Khởi tạo 6 tháng gần nhất với giá trị 0
        for (int i = 5; i >= 0; i--) {
            String label = now.minusMonths(i).format(formatter);
            monthlyMap.put(label, BigDecimal.ZERO);
        }

        // Điền dữ liệu
        for (Order order : orders) {
            if (order.getOrderDate() == null) continue;
            String label = order.getOrderDate().format(formatter);
            if (monthlyMap.containsKey(label)) {
                BigDecimal current = monthlyMap.get(label);
                BigDecimal orderAmount = order.getFinalAmount() != null ? order.getFinalAmount() : BigDecimal.ZERO;
                monthlyMap.put(label, current.add(orderAmount));
            }
        }

        return monthlyMap.entrySet().stream()
                .map(e -> new RevenueChartData(e.getKey(), e.getValue()))
                .collect(Collectors.toList());
    }

    @Transactional(readOnly = true)
    public byte[] exportRevenueCsv() {
        ByteArrayOutputStream baos = new ByteArrayOutputStream();
        try {
            // Ghi UTF-8 Byte Order Mark (BOM) để Microsoft Excel mở tiếng Việt không bị lỗi font
            baos.write(0xEF);
            baos.write(0xBB);
            baos.write(0xBF);

            PrintWriter writer = new PrintWriter(new OutputStreamWriter(baos, StandardCharsets.UTF_8));
            DateTimeFormatter dtf = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");
            LocalDateTime now = LocalDateTime.now();

            writer.println("BÁO CÁO DOANH THU & ĐƠN HÀNG - VIETTECH STORE");
            writer.println("Thời gian xuất báo cáo:," + now.format(dtf));
            writer.println();

            // Tổng quan
            List<Order> allOrders = orderRepository.findAll();
            List<Order> completedOrders = allOrders.stream()
                    .filter(o -> o.getStatus() == OrderStatus.COMPLETED)
                    .collect(Collectors.toList());

            BigDecimal totalRevenue = completedOrders.stream()
                    .filter(o -> o.getFinalAmount() != null)
                    .map(Order::getFinalAmount)
                    .reduce(BigDecimal.ZERO, BigDecimal::add);

            writer.println("1. TỔNG QUAN DOANH THU");
            writer.println("Tổng số đơn hàng:," + allOrders.size());
            writer.println("Đơn hàng hoàn thành:," + completedOrders.size());
            writer.println("Đơn hàng đã hủy:," + allOrders.stream().filter(o -> o.getStatus() == OrderStatus.CANCELLED).count());
            writer.println("Tổng doanh thu thực nhận (VND):," + totalRevenue);
            writer.println();

            // Doanh thu theo tháng
            writer.println("2. DOANH THU 6 THÁNG GẦN NHẤT");
            writer.println("Tháng,Doanh thu (VND)");
            List<RevenueChartData> monthly = calculateMonthlyRevenue(completedOrders);
            for (RevenueChartData item : monthly) {
                writer.println(escapeCsv(item.getLabel()) + "," + item.getValue());
            }
            writer.println();

            // Chi tiết đơn hàng hoàn thành
            writer.println("3. DANH SÁCH ĐƠN HÀNG HOÀN THÀNH");
            writer.println("Mã đơn,Ngày đặt,Khách hàng,Email,Số điện thoại,Địa chỉ,Phương thức thanh toán,Tạm tính (VND),Giảm giá (VND),Thực thu (VND)");

            for (Order order : completedOrders) {
                String customerName = order.getUser() != null ? (order.getUser().getFullName() != null ? order.getUser().getFullName() : order.getUser().getUsername()) : "Khách";
                String customerEmail = order.getUser() != null && order.getUser().getEmail() != null ? order.getUser().getEmail() : "";
                String customerPhone = order.getAddress() != null && order.getAddress().getPhone() != null ? order.getAddress().getPhone() : "";
                String customerAddress = order.getAddress() != null && order.getAddress().getFullAddress() != null ? order.getAddress().getFullAddress() : "";
                String paymentMethod = order.getPaymentMethod() != null ? order.getPaymentMethod().getName() : "";
                String orderDate = order.getOrderDate() != null ? order.getOrderDate().format(dtf) : "";

                BigDecimal total = order.getTotalAmount() != null ? order.getTotalAmount() : BigDecimal.ZERO;
                BigDecimal discount = order.getDiscountAmount() != null ? order.getDiscountAmount() : BigDecimal.ZERO;
                BigDecimal finalAmt = order.getFinalAmount() != null ? order.getFinalAmount() : BigDecimal.ZERO;

                writer.println(String.format("#%d,%s,%s,%s,%s,%s,%s,%s,%s,%s",
                        order.getId(),
                        escapeCsv(orderDate),
                        escapeCsv(customerName),
                        escapeCsv(customerEmail),
                        escapeCsv(customerPhone),
                        escapeCsv(customerAddress),
                        escapeCsv(paymentMethod),
                        total,
                        discount,
                        finalAmt
                ));
            }

            writer.flush();
            return baos.toByteArray();
        } catch (Exception e) {
            throw new RuntimeException("Lỗi khi xuất báo cáo doanh thu Excel", e);
        }
    }

    private String escapeCsv(String value) {
        if (value == null) return "";
        if (value.contains(",") || value.contains("\"") || value.contains("\n")) {
            return "\"" + value.replace("\"", "\"\"") + "\"";
        }
        return value;
    }
}
