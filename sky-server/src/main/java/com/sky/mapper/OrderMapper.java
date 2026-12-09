package com.sky.mapper;

import com.mybatisflex.core.BaseMapper;
import com.mybatisflex.core.paginate.Page;
import com.mybatisflex.core.query.QueryWrapper;
import com.mybatisflex.core.update.UpdateChain;
import com.sky.dto.GoodsSalesDTO;
import com.sky.dto.OrdersPageQueryDTO;
import com.sky.business.order.persistence.Orders;
import com.sky.order.model.OrderStatus;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.springframework.util.StringUtils;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

import static com.mybatisflex.core.query.QueryMethods.case_;
import static com.sky.business.order.persistence.table.OrdersTableDef.ORDERS;

/**
 * 订单 Mapper
 *
 * @author Yukk1o
 * @since 2026-12-09
 */
@Mapper
public interface OrderMapper extends BaseMapper<Orders> {

    /**
     * 插入订单数据
     *
     * @param orders 订单数据
     */
    void insertOrder(Orders orders);

    /**
     * 根据订单号和用户id查询订单
     *
     * @param orderNumber 订单号
     * @param userId 用户id
     * @return 订单信息
     */
    @Select("select * from orders where number = #{orderNumber} and user_id= #{userId}")
    Orders getByNumberAndUserId(String orderNumber, Long userId);

    /**
     * 修改订单信息
     *
     * @param orders 订单数据
     */
    void updateOrder(Orders orders);

    /**
     * 分页条件查询并按下单时间排序
     *
     * @param filter 查询条件
     * @return 分页数据
     */
    default Page<Orders> pageQuery(OrdersPageQueryDTO filter) {
        return pageQuery(filter, false);
    }

    /**
     * 分页查询订单，后厨队列按接单时间从早到晚排列
     *
     * @param filter 查询条件
     * @param orderByAcceptanceTime 是否按接单时间排列，未记录接单时间的订单排在末尾
     * @return 分页数据
     */
    default Page<Orders> pageQuery(OrdersPageQueryDTO filter, boolean orderByAcceptanceTime) {
        QueryWrapper query = QueryWrapper.create()
                .from(ORDERS)
                .where(ORDERS.NUMBER.like(filter.getNumber(), StringUtils.hasLength(filter.getNumber())))
                .and(ORDERS.PHONE.like(filter.getPhone(), StringUtils.hasLength(filter.getPhone())))
                .and(ORDERS.USER_ID.eq(filter.getUserId(), filter.getUserId() != null))
                .and(ORDERS.ORDER_TIME.ge(filter.getBeginTime(), filter.getBeginTime() != null))
                .and(ORDERS.ORDER_TIME.le(filter.getEndTime(), filter.getEndTime() != null));

        if (filter.getStatus() != null) {
            query.and(ORDERS.STATUS.eq(filter.getStatus().name()));
        }

        if (orderByAcceptanceTime) {
            query.orderBy(
                    case_().when(ORDERS.ACCEPT_TIME.isNull()).then(1).else_(0).end().asc(),
                    ORDERS.ACCEPT_TIME.asc(),
                    ORDERS.ID.asc());
        } else {
            query.orderBy(ORDERS.ORDER_TIME.desc());
        }

        return paginate(XmlQueryPage.of(filter.getPage(), filter.getPageSize()), query);
    }

    /**
     * 更新订单状态
     *
     * @param orderId 订单id
     * @param currentStatus 当前状态
     * @param targetStatus 目标状态
     * @param now 当前时间
     * @return 是否更新成功
     */
    default boolean acceptIfStatusMatches(
            Long orderId,
            OrderStatus currentStatus,
            OrderStatus targetStatus,
            LocalDateTime now) {
        return UpdateChain.of(this)
                .set(ORDERS.STATUS, targetStatus)
                .set(ORDERS.ACCEPT_TIME, now)
                .where(ORDERS.ID.eq(orderId))
                .and(ORDERS.STATUS.eq(currentStatus.name()))
                .update();
    }

    /**
     * 在原状态仍匹配时更新订单状态
     *
     * @param orderId 订单 ID
     * @param currentStatus 预期的原状态
     * @param targetStatus 目标状态
     * @return 是否更新成功
     */
    default boolean updateStatusIfMatches(Long orderId, OrderStatus currentStatus, OrderStatus targetStatus) {
        return UpdateChain.of(this)
                .set(ORDERS.STATUS, targetStatus)
                .where(ORDERS.ID.eq(orderId))
                .and(ORDERS.STATUS.eq(currentStatus.name()))
                .update();
    }

    /**
     * 在原状态仍匹配时记录送达状态和时间
     *
     * @param orderId 订单 ID
     * @param currentStatus 预期的原状态
     * @param targetStatus 目标状态
     * @param deliveryTime 送达时间
     * @return 是否更新成功
     */
    default boolean markDeliveredIfStatusMatches(
            Long orderId,
            OrderStatus currentStatus,
            OrderStatus targetStatus,
            LocalDateTime deliveryTime) {
        return UpdateChain.of(this)
                .set(ORDERS.STATUS, targetStatus)
                .set(ORDERS.DELIVERY_TIME, deliveryTime)
                .where(ORDERS.ID.eq(orderId))
                .and(ORDERS.STATUS.eq(currentStatus.name()))
                .update();
    }

    /**
     * 在订单仍属于该用户且原状态匹配时确认收货
     */
    default boolean confirmReceiptIfStatusMatches(
            Long orderId, Long userId, OrderStatus currentStatus, OrderStatus targetStatus) {
        return UpdateChain.of(this)
                .set(ORDERS.STATUS, targetStatus)
                .where(ORDERS.ID.eq(orderId))
                .and(ORDERS.USER_ID.eq(userId))
                .and(ORDERS.STATUS.eq(currentStatus.name()))
                .update();
    }

    /**
     * 批量确认已到期且仍处于原状态的订单
     */
    default void autoConfirmReceiptsBefore(
            LocalDateTime deliveryCutoff, OrderStatus currentStatus, OrderStatus targetStatus) {
        UpdateChain.of(this)
                .set(ORDERS.STATUS, targetStatus)
                .where(ORDERS.STATUS.eq(currentStatus.name()))
                .and(ORDERS.DELIVERY_TIME.le(deliveryCutoff))
                .update();
    }

    /**
     * 根据id查询订单
     *
     * @param id 订单ID
     * @return 订单信息
     */
    @Select("select * from orders where id=#{id}")
    Orders getById(Long id);

    /**
     * 根据状态统计订单数量
     *
     * @param status 订单状态
     * @return 订单数量
     */
    @Select("select count(id) from orders where status = #{status}")
    Integer countStatus(@Param("status") OrderStatus status);

    /**
     * 根据订单状态和下单时间查询订单
     *
     * @param status 订单状态
     * @param orderTime 下单时间
     * @return 订单列表
     */
    @Select("""
        select * from orders
        where status = #{status} and order_time < #{orderTime}
        """)
    List<Orders> getByStatusAndOrderTimeLt(
            @Param("status") OrderStatus status,
            @Param("orderTime") LocalDateTime orderTime);

    /**
     * 根据动态条件统计营业额数据
     *
     * @param map 查询条件
     * @return 营业额数据
     */
    Double sumByMap(Map<String, Object> map);

    /**
     * 根据动态条件统计订单数量
     *
     * @param map 查询条件
     * @return 订单数量
     */
    Integer countByMap(Map<String, Object> map);

    /**
     * 统计指定时间区间内的销量排名前10
     *
     * @param begin 起始时间
     * @param end 结束时间
     * @return 销量前十
     */
    List<GoodsSalesDTO> getSalesTop10(LocalDateTime begin,LocalDateTime end);
}
