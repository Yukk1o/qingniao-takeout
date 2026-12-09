-- Test orders store the names declared by the OrderStatus enum.
INSERT INTO `user` (`id`, `openid`, `name`, `create_time`)
VALUES (1, 'compose-test-user', '测试用户', NOW());

INSERT INTO `address_book` (`id`, `user_id`, `consignee`, `phone`, `detail`, `is_default`)
VALUES (1, 1, '测试用户', '10000000000', '测试地址', 1);

INSERT INTO `orders`
    (`id`, `number`, `status`, `user_id`, `address_book_id`, `order_time`, `checkout_time`,
     `pay_status`, `amount`, `remark`, `phone`, `address`, `user_name`, `consignee`)
SELECT test_order.id, test_order.number, test_order.status, 1, 1, NOW(), test_order.checkout_time,
       test_order.pay_status, d.price, test_order.remark, '10000000000', '测试地址', '测试用户', '测试用户'
FROM `dish` d
CROSS JOIN (
    SELECT 1 AS id, '900001' AS number, 'PENDING_PAYMENT' AS status, NULL AS checkout_time, 0 AS pay_status, '待付款样例' AS remark
    UNION ALL
    SELECT 2, '900002', 'PENDING_ACCEPTANCE', NOW(), 1, '模拟已付款，待门店接单'
) test_order
WHERE d.id = 46;

INSERT INTO `order_detail` (`order_id`, `dish_id`, `name`, `image`, `number`, `amount`)
SELECT o.id, d.id, d.name, d.image, 1, d.price
FROM `orders` o
JOIN `dish` d ON d.id = 46
WHERE o.id IN (1, 2);
