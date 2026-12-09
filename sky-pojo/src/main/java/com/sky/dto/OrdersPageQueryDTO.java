package com.sky.dto;

import com.sky.order.model.OrderStatus;
import lombok.Data;
import org.springframework.format.annotation.DateTimeFormat;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 订单分页查询DTO
 *
 * @author Yukk1o
 * @since 2026-12-09
 */
@Data
public class OrdersPageQueryDTO implements Serializable {

    private Integer page;

    private Integer pageSize;

    private String number;

    private String phone;

    private OrderStatus status;

    @DateTimeFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime beginTime;

    @DateTimeFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime endTime;

    private Long userId;

}
