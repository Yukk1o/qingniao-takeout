package com.sky.business.order.persistence;

import com.mybatisflex.annotation.Id;
import com.mybatisflex.annotation.KeyType;
import com.mybatisflex.annotation.Table;
import com.sky.order.model.OrderStatus;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 订单
 *
 * @author Yukk1o
 * @since 2026-12-09
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Table("orders")
public class Orders implements Serializable {

    /**
     * 支付状态 0未支付 1已支付 2退款
     */
    public static final Integer UN_PAID = 0;
    public static final Integer PAID = 1;
    public static final Integer REFUND = 2;

    @Serial
    private static final long serialVersionUID = 1L;

    @Id(keyType = KeyType.Auto)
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
     * 支付发送
     */
    private Integer payMethod;

    /**
     * 支付状态
     */
    private Integer payStatus;

    /**
     * 商家接单时间
     */
    private LocalDateTime acceptTime;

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
    private int packAmount;

    /**
     * 餐具数量
     */
    private int tablewareNumber;

    /**
     * 餐具数量状态(1: 按餐量提供 0: 选择具体数量)
     */
    private Integer tablewareStatus;
}
