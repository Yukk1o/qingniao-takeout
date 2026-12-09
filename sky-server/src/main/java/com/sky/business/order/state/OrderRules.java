package com.sky.business.order.state;

import com.sky.order.model.OrderStatus;
import com.sky.transition.Transition;
import com.sky.transition.TransitionRules;

import java.util.List;
import java.util.Set;

import static com.sky.business.order.state.OrderEventType.*;
import static com.sky.order.model.OrderStatus.*;

/**
 * 订单状态机规则
 *
 * @author Yukk1o
 * @since 2026-12-09
 */
public final class OrderRules {

    private OrderRules() {
    }

    public static final TransitionRules<OrderStatus, OrderEventType> RULES =
            new TransitionRules<>(
                    List.of(
                            // 待付款：支付成功进入待接单，超时或用户主动取消则结束订单
                            new Transition<>(PENDING_PAYMENT, PAYMENT_CONFIRMED, PENDING_ACCEPTANCE),
                            new Transition<>(PENDING_PAYMENT, PAYMENT_TIMED_OUT, CANCELLED),
                            new Transition<>(PENDING_PAYMENT, BUYER_CANCELLED, CANCELLED),

                            // 门店履约：先接单备餐，再确认出餐
                            new Transition<>(PENDING_ACCEPTANCE, MERCHANT_ACCEPTED, ACCEPTED),
                            new Transition<>(ACCEPTED, FOOD_READY, READY_FOR_PICKUP),

                            // 骑手履约：取货后开始配送，送达后等待用户确认
                            new Transition<>(READY_FOR_PICKUP, COURIER_PICKED_UP, DELIVERING),
                            new Transition<>(DELIVERING, COURIER_DELIVERED, DELIVERED),

                            // 收货确认：用户主动确认，或送达后超过确认时限由系统确认
                            new Transition<>(DELIVERED, BUYER_CONFIRMED, COMPLETED),
                            new Transition<>(DELIVERED, AUTO_CONFIRMED, COMPLETED)
                    ),
                    Set.of(COMPLETED, CANCELLED)
            );
}
