package com.sky.business.order.service;

import com.alibaba.fastjson2.JSON;
import com.mybatisflex.core.paginate.Page;
import com.mybatisflex.core.update.UpdateChain;
import com.sky.business.order.persistence.Orders;
import com.sky.business.order.state.OrderEventType;
import com.sky.business.order.state.OrderRules;
import com.sky.constant.MessageConstant;
import com.sky.context.BaseContext;
import com.sky.dto.*;
import com.sky.entity.*;
import com.sky.exception.AddressBookBusinessException;
import com.sky.exception.OrderBusinessException;
import com.sky.exception.ShoppingCartBusinessException;
import com.sky.mapper.*;
import com.sky.order.model.OrderStatus;
import com.sky.result.PageResult;
import com.sky.utils.WeChatPayUtil;
import com.sky.vo.OrderPaymentVO;
import com.sky.vo.OrderStatisticsVO;
import com.sky.vo.OrderSubmitVO;
import com.sky.vo.OrderVO;
import com.sky.websocket.WebSocketServer;
import lombok.AllArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.BeanUtils;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.CollectionUtils;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

import static com.sky.business.order.persistence.table.OrdersTableDef.ORDERS;

/**
 * 订单服务实现类
 *
 * @author Yukk1o
 * @since 2026-12-09
 */
@Service
@Slf4j
@AllArgsConstructor
public class OrderServiceImpl implements OrderService {

    private OrderMapper orderMapper;
    private OrderDetailMapper orderDetailMapper;
    private AddressBookMapper addressBookMapper;
    private ShoppingCartMapper shoppingCartMapper;
    private WeChatPayUtil weChatPayUtil;
    private WebSocketServer webSocketServer;

    /**
     * 用户下单
     *
     * @param ordersSubmitDTO 订单提交参数
     * @return 订单提交结果
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public OrderSubmitVO submitOrder(OrdersSubmitDTO ordersSubmitDTO) {

        // 1. 处理各种业务异常 (地址簿为空, 购物车数据为空)
        AddressBook addressBook = addressBookMapper.getById(ordersSubmitDTO.getAddressBookId());
        if (addressBook == null) {
            // 抛出业务异常
            throw new AddressBookBusinessException(MessageConstant.ADDRESS_BOOK_IS_NULL);
        }

        // TODO: 检查用户的收货地址是否超出配送范围

        // 查询当前用户的购物车数据
        Long userId = BaseContext.getCurrentId();

        ShoppingCart shoppingCart = new ShoppingCart();
        shoppingCart.setUserId(userId);
        List<ShoppingCart> shoppingCartList = shoppingCartMapper.list(shoppingCart);

        if (shoppingCartList == null || shoppingCartList.isEmpty()) {
            // 抛出业务异常
            throw new ShoppingCartBusinessException(MessageConstant.SHOPPING_CART_IS_NULL);
        }

        // 2. 向订单表插入 1 条数据
        Orders orders = new Orders();
        BeanUtils.copyProperties(ordersSubmitDTO, orders);
        orders.setOrderTime(LocalDateTime.now());
        orders.setPayStatus(Orders.UN_PAID);
        orders.setStatus(OrderStatus.PENDING_PAYMENT);
        orders.setNumber(String.valueOf(System.currentTimeMillis()));
        orders.setAddress(addressBook.getDetail());
        orders.setPhone(addressBook.getPhone());
        orders.setConsignee(addressBook.getConsignee());
        orders.setUserId(userId);

        orderMapper.insertOrder(orders);

        List<OrderDetail> orderDetailList = new ArrayList<>();
        // 3. 向订单明细表插入 n 条数据
        for (ShoppingCart cart : shoppingCartList) {
            OrderDetail orderDetail = new OrderDetail();
            BeanUtils.copyProperties(cart, orderDetail);
            orderDetail.setOrderId(orders.getId());
            orderDetailList.add(orderDetail);
        }

        orderDetailMapper.insertBatch(orderDetailList);

        // 4. 清空当前用户的购物车数据
        shoppingCartMapper.deleteByUserId(userId);

        // 5. 封装 VO 返回结果
        return OrderSubmitVO.builder()
                .id(orders.getId())
                .orderTime(orders.getOrderTime())
                .orderNumber(orders.getNumber())
                .orderAmount(orders.getAmount())
                .build();
    }

    /**
     * 订单支付
     *
     * @param ordersPaymentDTO 订单支付参数
     * @return 订单支付结果
     */
    @Override
    public OrderPaymentVO payment(OrdersPaymentDTO ordersPaymentDTO) {
        // TODO: 调用支付订单创建策略创建订单
        return null;
    }

    /**
     * 支付成功回调, 更新订单状态
     *
     * @param outTradeNo 商户订单号
     */
    @Override
    public void paySuccess(String outTradeNo) {
        // 当前登录用户 id
        Long userId = BaseContext.getCurrentId();

        // 根据订单号查询当前用户的订单
        Orders ordersDb = orderMapper.getByNumberAndUserId(outTradeNo, userId);

        // 根据订单 id 更新订单的状态, 支付方式, 支付状态, 结账时间
        Orders orders = Orders.builder()
                .id(ordersDb.getId())
                .status(OrderStatus.PENDING_ACCEPTANCE)
                .payStatus(Orders.PAID)
                .checkoutTime(LocalDateTime.now())
                .build();

        orderMapper.updateOrder(orders);

        // 通过 WebSocket 向客户端浏览器推送消息, type orderId content
        Map<String, ? extends Serializable> map = Map.of(
                "type", 1,
                "orderId", ordersDb.getId(),
                "content", "订单号：" + outTradeNo
        );

        String json = JSON.toJSONString(map);
        webSocketServer.sendToAllClient(json);
    }

    /**
     * 用户端订单分页查询
     *
     * @param pageNum 当前页数
     * @param pageSize 每页大小
     * @param status 订单状态
     * @return 订单分页查询结果
     */
    @Override
    public PageResult pageQuery4User(int pageNum, int pageSize, OrderStatus status) {
        OrdersPageQueryDTO ordersPageQueryDTO = new OrdersPageQueryDTO();
        ordersPageQueryDTO.setPage(pageNum);
        ordersPageQueryDTO.setPageSize(pageSize);
        ordersPageQueryDTO.setUserId(BaseContext.getCurrentId());
        ordersPageQueryDTO.setStatus(status);

        // 分页条件查询
        Page<Orders> page = orderMapper.pageQuery(ordersPageQueryDTO);

        List<OrderVO> list = new ArrayList<>();

        // 查询出订单明细, 并封装入 OrderVO 进行响应
        if (page.hasRecords()) {
            for (Orders orders : page.getRecords()) {
                Long orderId = orders.getId();

                // 查询订单明细
                List<OrderDetail> orderDetails = orderDetailMapper.getByOrderId(orderId);

                OrderVO orderVO = new OrderVO();
                BeanUtils.copyProperties(orders, orderVO);
                orderVO.setOrderDetailList(orderDetails);

                list.add(orderVO);
            }
        }
        return new PageResult(page.getTotalRow(), list);
    }

    /**
     * 查询订单详情
     *
     * @param id 订单 id
     * @return 订单详情
     */
    @Override
    public OrderVO details(Long id) {
        // 根据 id 查询订单
        Orders orders = orderMapper.getById(id);

        // 查询该订单对应的菜品/套餐明细
        List<OrderDetail> orderDetailList = orderDetailMapper.getByOrderId(orders.getId());

        // 将该订单及其详情封装到 OrderVO 并返回
        OrderVO orderVO = new OrderVO();
        BeanUtils.copyProperties(orders, orderVO);
        orderVO.setOrderDetailList(orderDetailList);

        return orderVO;
    }

    /**
     * 用户取消自己的待付款订单
     *
     * @param id 订单 id
     */
    @Override
    public void userCancelById(Long id) {
        Long userId = BaseContext.getCurrentId();
        Orders order = requireOwnedOrder(id, userId);

        OrderStatus currentStatus = order.getStatus();
        OrderStatus targetStatus = OrderRules.RULES.resolve(currentStatus, OrderEventType.BUYER_CANCELLED)
                .orElseThrow(() -> new OrderBusinessException(MessageConstant.ORDER_STATUS_ERROR));

        boolean updated = UpdateChain.of(orderMapper)
                .set(ORDERS.STATUS, targetStatus)
                .set(ORDERS.CANCEL_REASON, "用户取消")
                .set(ORDERS.CANCEL_TIME, LocalDateTime.now())
                .where(ORDERS.ID.eq(id))
                .and(ORDERS.USER_ID.eq(userId))
                .and(ORDERS.STATUS.eq(currentStatus))
                .and(ORDERS.PAY_STATUS.eq(Orders.UN_PAID))
                .update();
        if (!updated) {
            throw new OrderBusinessException(MessageConstant.ORDER_STATUS_ERROR);
        }
    }

    /**
     * 再来一单
     *
     * @param id 订单 id
     */
    @Override
    public void repetition(Long id) {
        // 查询当前用户 id
        Long userId = BaseContext.getCurrentId();

        // 根据订单 id 查询当前订单详情
        List<OrderDetail> orderDetailList = orderDetailMapper.getByOrderId(id);

        // 将订单详情对象转换为购物车对象
        List<ShoppingCart> shoppingCartList = orderDetailList.stream().map(x -> {
            ShoppingCart shoppingCart = new ShoppingCart();

            // 将原订单详情里面的菜品信息重新复制到购物车对象中
            BeanUtils.copyProperties(x, shoppingCart, "id");
            shoppingCart.setUserId(userId);
            shoppingCart.setCreateTime(LocalDateTime.now());

            return shoppingCart;
        }).collect(Collectors.toList());

        // 将购物车对象批量添加到数据库
        shoppingCartMapper.insertBatch(shoppingCartList);
    }

    /**
     * 条件搜索订单
     *
     * @param ordersPageQueryDTO 订单分页查询条件
     * @return 订单分页查询结果
     */
    @Override
    public PageResult conditionSearch(OrdersPageQueryDTO ordersPageQueryDTO) {
        boolean kitchenQueue = ordersPageQueryDTO.getStatus() == OrderStatus.ACCEPTED;
        Page<Orders> page = orderMapper.pageQuery(ordersPageQueryDTO, kitchenQueue);

        // 部分订单状态, 需要额外返回订单菜品信息, 将 Orders 转化为 OrderVO
        List<OrderVO> orderVOList = getOrderVOList(page);

        return new PageResult(page.getTotalRow(), orderVOList);
    }

    /**
     * 将订单分页结果转为 VO 列表, 补充菜品信息
     *
     * @param page 订单分页结果
     * @return 订单 VO 列表
     */
    private List<OrderVO> getOrderVOList(Page<Orders> page) {
        LocalDateTime now = LocalDateTime.now();
        // 需要返回订单菜品信息, 自定义 OrderVO 响应结果
        List<OrderVO> orderVOList = new ArrayList<>();

        List<Orders> ordersList = page.getRecords();
        if (!CollectionUtils.isEmpty(ordersList)) {
            for (Orders orders : ordersList) {
                // 将共同字段复制到 OrderVO
                OrderVO orderVO = new OrderVO();
                BeanUtils.copyProperties(orders, orderVO);
                if (orders.getStatus() == OrderStatus.ACCEPTED && orders.getAcceptTime() != null) {
                    long waitingSeconds = Duration.between(orders.getAcceptTime(), now).getSeconds();
                    orderVO.setSecondsSinceAccepted(Math.max(0, waitingSeconds));
                }
                String orderDishes = getOrderDishesStr(orders);

                // 将订单菜品信息封装到 orderVO 中, 并添加到 orderVOList
                orderVO.setOrderDishes(orderDishes);
                orderVOList.add(orderVO);
            }
        }
        return orderVOList;
    }

    /**
     * 根据订单 id 获取菜品信息字符串
     *
     * @param orders 订单
     * @return 菜品信息字符串
     */
    private String getOrderDishesStr(Orders orders) {
        // 查询订单菜品详情信息 (订单中的菜品和数量)
        List<OrderDetail> orderDetailList = orderDetailMapper.getByOrderId(orders.getId());

        // 将每一条订单菜品信息拼接为字符串 (格式: 宫保鸡丁*3;)
        List<String> orderDishList = orderDetailList.stream().map(
                x -> x.getName() + "*" + x.getNumber() + ";").collect(Collectors.toList()
        );

        // 将该订单对应的所有菜品信息拼接在一起
        return String.join("", orderDishList);
    }

    /**
     * 统计各状态订单数量
     *
     * @return 订单统计结果
     */
    @Override
    public OrderStatisticsVO statistics() {
        Integer toBeConfirmed = orderMapper.countStatus(OrderStatus.PENDING_ACCEPTANCE);
        Integer confirmed = orderMapper.countStatus(OrderStatus.ACCEPTED);
        Integer readyForPickup = orderMapper.countStatus(OrderStatus.READY_FOR_PICKUP);
        Integer deliveryInProgress = orderMapper.countStatus(OrderStatus.DELIVERING);

        // 将查询出的数据封装到 orderStatisticsVO 中响应
        OrderStatisticsVO orderStatisticsVO = new OrderStatisticsVO();
        orderStatisticsVO.setToBeConfirmed(toBeConfirmed);
        orderStatisticsVO.setConfirmed(confirmed);
        orderStatisticsVO.setReadyForPickup(readyForPickup);
        orderStatisticsVO.setDeliveryInProgress(deliveryInProgress);
        return orderStatisticsVO;
    }

    /**
     * 商家接单
     *
     * @param orderId 订单 ID
     */
    @Override
    public void confirm(Long orderId) {
        Orders order = orderMapper.getById(orderId);
        if (order == null) {
            throw new OrderBusinessException(MessageConstant.ORDER_NOT_FOUND);
        }

        OrderStatus currentStatus = order.getStatus();
        OrderStatus targetStatus = OrderRules.RULES
                .resolve(currentStatus, OrderEventType.MERCHANT_ACCEPTED)
                .orElseThrow(() ->
                        new OrderBusinessException(MessageConstant.ORDER_STATUS_ERROR));

        boolean accepted = orderMapper.acceptIfStatusMatches(
                orderId, currentStatus, targetStatus, LocalDateTime.now()
        );
        if (!accepted) {
            throw new OrderBusinessException(MessageConstant.ORDER_STATUS_ERROR);
        }
    }

    /**
     * 商家确认出餐
     *
     * @param orderId 订单 ID
     */
    @Override
    public void markFoodReady(Long orderId) {
        Orders order = orderMapper.getById(orderId);
        if (order == null) {
            throw new OrderBusinessException(MessageConstant.ORDER_NOT_FOUND);
        }

        OrderStatus currentStatus = order.getStatus();
        OrderStatus targetStatus = OrderRules.RULES
                .resolve(currentStatus, OrderEventType.FOOD_READY)
                .orElseThrow(() ->
                        new OrderBusinessException(MessageConstant.ORDER_STATUS_ERROR));

        if (!orderMapper.updateStatusIfMatches(orderId, currentStatus, targetStatus)) {
            throw new OrderBusinessException(MessageConstant.ORDER_STATUS_ERROR);
        }
    }

    /**
     * 商家拒单
     *
     * @param ordersRejectionDTO 拒单参数
     * @throws Exception 异常
     */
    @Override
    public void rejection(OrdersRejectionDTO ordersRejectionDTO) throws Exception {
        // 根据 id 查询订单
        Orders ordersDb = orderMapper.getById(ordersRejectionDTO.getId());

        // 订单只有存在且状态为 2 (待接单) 才可以拒单
        if (ordersDb == null || !ordersDb.getStatus().equals(OrderStatus.PENDING_ACCEPTANCE)) {
            throw new OrderBusinessException(MessageConstant.ORDER_STATUS_ERROR);
        }

        // 支付状态
        Integer payStatus = ordersDb.getPayStatus();
        if (Objects.equals(payStatus, Orders.PAID)) {
            // 用户已支付, 需要退款
            String refund = weChatPayUtil.refund(
                    ordersDb.getNumber(),
                    ordersDb.getNumber(),
                    new BigDecimal("0.01"),
                    new BigDecimal("0.01"));
            log.info("申请退款：{}", refund);
        }

        // 拒单需要退款, 根据订单 id 更新订单状态, 拒单原因, 取消时间
        Orders orders = new Orders();
        orders.setId(ordersDb.getId());
        orders.setStatus(OrderStatus.CANCELLED);
        orders.setRejectionReason(ordersRejectionDTO.getRejectionReason());
        orders.setCancelTime(LocalDateTime.now());

        orderMapper.updateOrder(orders);
    }

    /**
     * 商家取消订单
     *
     * @param ordersCancelDTO 商家取消订单参数
     * @throws Exception 异常
     */
    @Override
    public void cancel(OrdersCancelDTO ordersCancelDTO) throws Exception {
        // 根据 id 查询订单
        Orders ordersDb = orderMapper.getById(ordersCancelDTO.getId());

        // 支付状态
        Integer payStatus = ordersDb.getPayStatus();
        if (payStatus == 1) {
            // 用户已支付, 需要退款
            String refund = weChatPayUtil.refund(
                    ordersDb.getNumber(),
                    ordersDb.getNumber(),
                    new BigDecimal("0.01"),
                    new BigDecimal("0.01"));
            log.info("申请退款：{}", refund);
        }

        // 管理端取消订单需要退款, 根据订单 id 更新订单状态, 取消原因, 取消时间
        Orders orders = new Orders();
        orders.setId(ordersCancelDTO.getId());
        orders.setStatus(OrderStatus.CANCELLED);
        orders.setCancelReason(ordersCancelDTO.getCancelReason());
        orders.setCancelTime(LocalDateTime.now());
        orderMapper.updateOrder(orders);
    }

    /**
     * 商家派送订单
     *
     * @param id 订单 id
     */
    @Override
    public void delivery(Long id) {
        // 根据 id 查询订单
        Orders order = orderMapper.getById(id);

        if (order == null) {
            throw new OrderBusinessException(MessageConstant.ORDER_NOT_FOUND);
        }

        OrderStatus currentStatus = order.getStatus();
        OrderStatus targetStatus = OrderRules.RULES
                .resolve(currentStatus, OrderEventType.COURIER_PICKED_UP)
                .orElseThrow(() ->
                        new OrderBusinessException(MessageConstant.ORDER_STATUS_ERROR));

        if (!orderMapper.updateStatusIfMatches(id, currentStatus, targetStatus)) {
            throw new OrderBusinessException(MessageConstant.ORDER_STATUS_ERROR);
        }
    }

    /**
     * 确认订单送达
     *
     * @param orderId 订单 ID
     */
    @Override
    public void markDelivered(Long orderId) {
        Orders order = orderMapper.getById(orderId);
        if (order == null) {
            throw new OrderBusinessException(MessageConstant.ORDER_NOT_FOUND);
        }

        OrderStatus currentStatus = order.getStatus();
        OrderStatus targetStatus = OrderRules.RULES
                .resolve(currentStatus, OrderEventType.COURIER_DELIVERED)
                .orElseThrow(() ->
                        new OrderBusinessException(MessageConstant.ORDER_STATUS_ERROR));

        if (!orderMapper.markDeliveredIfStatusMatches(orderId, currentStatus, targetStatus, LocalDateTime.now())) {
            throw new OrderBusinessException(MessageConstant.ORDER_STATUS_ERROR);
        }
    }

    @Override
    public void confirmReceipt(Long orderId) {
        Long userId = BaseContext.getCurrentId();
        Orders order = requireOwnedOrder(orderId, userId);

        OrderStatus currentStatus = order.getStatus();
        OrderStatus targetStatus = OrderRules.RULES
                .resolve(currentStatus, OrderEventType.BUYER_CONFIRMED)
                .orElseThrow(() -> new OrderBusinessException(MessageConstant.ORDER_STATUS_ERROR));

        if (!orderMapper.confirmReceiptIfStatusMatches(orderId, userId, currentStatus, targetStatus)) {
            throw new OrderBusinessException(MessageConstant.ORDER_STATUS_ERROR);
        }
    }

    @Override
    public void autoConfirmReceipts(LocalDateTime deliveryCutoff) {
        OrderStatus currentStatus = OrderStatus.DELIVERED;
        OrderStatus targetStatus = OrderRules.RULES
                .resolve(currentStatus, OrderEventType.AUTO_CONFIRMED)
                .orElseThrow(() -> new IllegalStateException("缺少自动确认收货规则"));

        orderMapper.autoConfirmReceiptsBefore(deliveryCutoff, currentStatus, targetStatus);
    }

    private Orders requireOwnedOrder(Long orderId, Long userId) {
        Orders order = orderMapper.getById(orderId);
        if (order == null || userId == null || !userId.equals(order.getUserId())) {
            throw new OrderBusinessException(MessageConstant.ORDER_NOT_FOUND);
        }
        return order;
    }

    /**
     * 客户催单
     *
     * @param id 订单 id
     */
    @Override
    public void reminder(Long id) {
        // 根据 id 查询订单
        Orders ordersDb = orderMapper.getById(id);

        // 校验订单是否存在
        if (ordersDb == null) {
            throw new OrderBusinessException(MessageConstant.ORDER_STATUS_ERROR);
        }

        Map<String, ? extends Serializable> map = Map.of(
                "type", 2,
                "orderId", id,
                "content", "订单号：" + ordersDb.getNumber()
        );

        // 通过 WebSocket 向客户端浏览器推送消息
        webSocketServer.sendToAllClient(JSON.toJSONString(map));
    }
}
