package com.sky.business.order.state;

/**
 * 订单事件类型
 *
 * @author Yukk1o
 * @since 2026-12-09
 */
public enum OrderEventType {
    /**
     * 支付已确认
     */
    PAYMENT_CONFIRMED,
    /**
     * 待付款超时
     */
    PAYMENT_TIMED_OUT,
    /**
     * 用户主动取消未付款订单
     */
    BUYER_CANCELLED,
    /**
     * 门店接单
     */
    MERCHANT_ACCEPTED,
    /**
     * 门店确认出餐
     */
    FOOD_READY,
    /**
     * 骑手确认取货
     */
    COURIER_PICKED_UP,
    /**
     * 骑手确认送达
     */
    COURIER_DELIVERED,
    /**
     * 用户确认收货
     */
    BUYER_CONFIRMED,
    /**
     * 自动确认收货
     */
    AUTO_CONFIRMED
}
