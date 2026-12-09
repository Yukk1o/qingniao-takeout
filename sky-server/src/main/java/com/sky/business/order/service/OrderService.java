package com.sky.business.order.service;

import com.sky.dto.*;
import com.sky.order.model.OrderStatus;
import com.sky.result.PageResult;
import com.sky.vo.OrderPaymentVO;
import com.sky.vo.OrderStatisticsVO;
import com.sky.vo.OrderSubmitVO;
import com.sky.vo.OrderVO;

import java.time.LocalDateTime;

/**
 * 订单服务
 *
 * @author Yukk1o
 * @since 2026-12-09
 */
public interface OrderService {

    /**
     * 用户下单
     *
     * @param ordersSubmitDTO 订单提交参数
     * @return 订单提交结果
     */
    OrderSubmitVO submitOrder(OrdersSubmitDTO ordersSubmitDTO);

    /**
     * 订单支付
     *
     * @param ordersPaymentDTO 订单支付参数
     * @return 订单支付结果
     * @throws Exception 异常
     */
    OrderPaymentVO payment(OrdersPaymentDTO ordersPaymentDTO) throws Exception;

    /**
     * 支付成功回调, 更新订单状态
     *
     * @param outTradeNo 商户订单号
     */
    void paySuccess(String outTradeNo);

    /**
     * 用户端订单分页查询
     *
     * @param page 当前页数
     * @param pageSize 每页大小
     * @param status 订单状态
     * @return 订单分页查询结果
     */
    PageResult pageQuery4User(int page, int pageSize, OrderStatus status);

    /**
     * 查询订单详情
     *
     * @param id 订单 id
     * @return 订单详情
     */
    OrderVO details(Long id);

    /**
     * 用户取消订单
     *
     * @param id 订单 id
     * @throws Exception 异常
     */
    void userCancelById(Long id) throws Exception;

    /**
     * 再来一单
     *
     * @param id 订单 id
     */
    void repetition(Long id);

    /**
     * 条件搜索订单
     *
     * @param ordersPageQueryDTO 订单分页查询条件
     * @return 订单分页查询结果
     */
    PageResult conditionSearch(OrdersPageQueryDTO ordersPageQueryDTO);

    /**
     * 统计各状态订单数量
     *
     * @return 订单统计结果
     */
    OrderStatisticsVO statistics();

    /**
     * 商家接单
     *
     * @param orderId 订单 ID
     */
    void confirm(Long orderId);

    /**
     * 商家确认出餐
     *
     * @param orderId 订单 ID
     */
    void markFoodReady(Long orderId);

    /**
     * 商家拒单
     *
     * @param ordersRejectionDTO 拒单参数
     * @throws Exception 异常
     */
    void rejection(OrdersRejectionDTO ordersRejectionDTO) throws Exception;

    /**
     * 商家取消订单
     *
     * @param ordersCancelDTO 商家取消订单参数
     * @throws Exception 异常
     */
    void cancel(OrdersCancelDTO ordersCancelDTO) throws Exception;

    /**
     * 商家派送订单
     *
     * @param id 订单 id
     */
    void delivery(Long id);

    /**
     * 确认订单送达
     *
     * @param orderId 订单 ID
     */
    void markDelivered(Long orderId);

    /**
     * 用户确认本人订单已收货
     *
     * @param orderId 订单 ID
     */
    void confirmReceipt(Long orderId);

    /**
     * 自动完成已超过收货确认时限的订单
     *
     * @param deliveryCutoff 最晚纳入本次确认的送达时间
     */
    void autoConfirmReceipts(LocalDateTime deliveryCutoff);

    /**
     * 客户催单
     *
     * @param id 订单 id
     */
    void reminder(Long id);
}
