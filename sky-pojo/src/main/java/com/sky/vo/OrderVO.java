package com.sky.vo;

import com.sky.entity.OrderDetail;
import com.sky.order.model.OrderStatus;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 订单VO
 *
 * @author Yukk1o
 * @since 2026-12-09
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class OrderVO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    private Long id;

    /**
     * 订单号
     */
    private String number;

    /**
     * 订单状态
     */
    private OrderStatus status;

    /**
     * 用户id
     */
    private Long userId;

    /**
     * 收货地址id
     */
    private Long addressBookId;

    /**
     * 订单时间
     */
    private LocalDateTime orderTime;

    /**
     * 下单时间
     */
    private LocalDateTime checkoutTime;

    /**
     * 商家接单时间
     */
    private LocalDateTime acceptTime;

    /**
     * 查询时已等待出餐的秒数
     */
    private Long secondsSinceAccepted;

    /**
     * 支付发送
     */
    private Integer payMethod;

    /**
     * 支付状态
     */
    private Integer payStatus;

    /**
     * 订单金额
     */
    private BigDecimal amount;

    /**
     * 备注
     */
    private String remark;

    /**
     * 用户名
     */
    private String userName;

    /**
     * 用户手机号
     */
    private String phone;

    /**
     * 收货地址
     */
    private String address;

    /**
     * 收货人
     */
    private String consignee;

    /**
     * 取消原因
     */
    private String cancelReason;

    /**
     * 拒单原因
     */
    private String rejectionReason;

    /**
     * 取消时间
     */
    private LocalDateTime cancelTime;

    /**
     * 预计送达时间
     */
    private LocalDateTime estimatedDeliveryTime;

    /**
     * 配送方式(1: 立即配送 2: 选择具体时间配送)
     */
    private Integer deliveryStatus;

    /**
     * 配送时间
     */
    private LocalDateTime deliveryTime;

    /**
     * 打包数量
     */
    private Integer packAmount;

    /**
     * 餐具数量
     */
    private Integer tablewareNumber;

    /**
     * 餐具数量状态(1: 按餐量提供 0: 选择具体数量)
     */
    private Integer tablewareStatus;

    /**
     * 订单菜品
     */
    private String orderDishes;

    /**
     * 订单明细列表
     */
    private List<OrderDetail> orderDetailList;

}
