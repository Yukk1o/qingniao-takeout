package com.sky.business.order.task;

import com.sky.business.order.persistence.Orders;
import com.sky.business.order.service.OrderService;
import com.sky.mapper.OrderMapper;
import com.sky.order.model.OrderStatus;
import lombok.AllArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 定时任务类，定时处理订单状态
 *
 * @author Yukk1o
 * @since 2026-12-09
 */
@Component
@Slf4j
@AllArgsConstructor
public class OrderTask {

    private static final long AUTO_CONFIRM_AFTER_HOURS = 1;

    private final OrderMapper orderMapper;
    private final OrderService orderService;

    /**
     * 处理超时订单的方法
     */
    @Scheduled(cron = "0 * * * * ? ")
    public void processTimeoutOrder(){
        log.info("定时处理超时订单：{}", LocalDateTime.now());

        LocalDateTime time = LocalDateTime.now().plusMinutes(-15);

        // select * from orders where status = ? and order_time < (当前时间 - 15分钟)
        List<Orders> ordersList = orderMapper.getByStatusAndOrderTimeLt(OrderStatus.PENDING_PAYMENT, time);

        if(ordersList != null && !ordersList.isEmpty()){
            for (Orders orders : ordersList) {
                orders.setStatus(OrderStatus.CANCELLED);
                orders.setCancelReason("订单超时，自动取消");
                orders.setCancelTime(LocalDateTime.now());
                orderMapper.updateOrder(orders);
            }
        }
    }

    /**
     * 定时确认超过收货确认时限的已送达订单
     */
    @Scheduled(cron = "${sky.order.auto-confirm-cron:0 * * * * ?}")
    public void processReceiptConfirmation() {
        LocalDateTime deliveryCutoff = LocalDateTime.now().minusHours(AUTO_CONFIRM_AFTER_HOURS);
        orderService.autoConfirmReceipts(deliveryCutoff);
    }
}
