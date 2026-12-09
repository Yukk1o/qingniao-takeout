package com.sky.order.model;

/**
 * 订单状态枚举
 *
 * @author Yukk1o
 * @since 2026-12-09
 */
public enum OrderStatus {
    /**
     * 待付款
     */
    PENDING_PAYMENT,
    /**
     * 待门店接单
     */
    PENDING_ACCEPTANCE,
    /**
     * 已接单,备餐中
     */
    ACCEPTED,
    /**
     * 已出餐,待取餐
     */
    READY_FOR_PICKUP,
    /**
     * 配送中
     */
    DELIVERING,
    /**
     * 已送达,带用户确认
     */
    DELIVERED,
    /**
     * 已完成
     */
    COMPLETED,
    /**
     * 已取消
     */
    CANCELLED,
}
