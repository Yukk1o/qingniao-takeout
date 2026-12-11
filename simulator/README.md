# 青鸟外卖模拟器

青鸟外卖的 Go 测试模块，用来模拟「客户下单付款 → 商家接单出餐 → 骑手取送 → 客户收货」。

| 当前可用 | 待实现 |
| --- | --- |
| 三端动作与状态协议、账号绑定接口、离线数据集读取、协议测试 | 角色执行与调度、Mock 钱包与收银台、Java 支付网关适配 |

## 本地验证

在仓库根目录用 Go 1.26 或更新版本执行下列命令。测试覆盖三端正常轨迹、非法状态动作、Mock 开户参数和 CSV/ZIP 导入。

```sh
cd simulator
go test ./...
go vet ./...
```

## 从数据集生成下单需求

读取器支持美团运单文件 `all_waybill_info_meituan_0322.csv.zip` 或解压后的 `all_waybill_info_meituan_0322.csv`。将文件放在项目外，`ScenarioSpec.WorldRef` 填写本地路径。以下示例读取 `2022-10-17` 的 `0` 号业务片区，筛选字段留空时读取该维度的全部数据。 [官方数据集](https://github.com/meituan/Meituan-INFORMS-TSL-Research-Challenge) · [使用许可](https://github.com/meituan/Meituan-INFORMS-TSL-Research-Challenge/blob/main/License.txt)

```go
data, err := dataset.LoadMeituan(ctx, scenario.WorldRef, dataset.Selection{
    Date:   "20221017",
    AreaID: "0",
})
```

| 返回字段 | 用途 |
| --- | --- |
| `Orders` | 按 `order_id` 合并重复派单记录，再按 `platform_order_time` 排序，供调度器生成下单需求 |
| `ShopIDs` | 入选订单涉及的门店 ID |
| `CourierIDs` | 筛选范围出现过的全部骑手 ID |
| `AcceptedCourierIDs` | 上述骑手中实际接受过派单的 ID |
| `MatchedWaybills` | 去重前匹配到的运单行数 |

源坐标按脱敏整数保留。真实路网测试使用另行配置的测试点或路线成本。测试账号、骑手班次和实际派单由场景及青鸟业务层处理。

## Java 后端如何接入 Mock 支付

**测试支付使用 Mock 钱包。** 模拟器在运行准备阶段为测试买家指定账号和可选的开户余额。Mock 服务维护余额和支付结果，青鸟 Java 服务维护平台支付单并推进订单状态。发起支付、买家确认、核验结果的次序如下。

1. 青鸟创建平台支付单，调用 Mock 创建交易并取得 `checkoutUrl`。
2. 测试买家确认付款。Mock 按平台支付单号最多扣款一次，余额不足时返回失败。
3. 青鸟通过支付通知或主动查单确认结果。支付成功后推进订单，商家模拟器看到待接单状态再接单。

### 网关映射草案

测试环境注册 `MockPaymentGateway`，通过 `channel()` 返回 `PayChannel.MOCK`。当前 Java 接口已有 `channel()` 和 `initiate(InitiatePayment)`，查单、关单、通知验签及以下路由待实现。

| Java 方法 | HTTP 方向与路由 | 请求与结果 |
| --- | --- | --- |
| `initiate` | Java → `POST /mock/v1/trades` | 传 `paymentNo`、`amountMinor`、`currency`、`subject`、`expiresAt`。用返回的 `checkoutUrl` 构造 `PaymentAction(REDIRECT, checkoutUrl)` |
| `query` | Java → `GET /mock/v1/trades/{paymentNo}` | 返回 `PENDING`、`PAID` 或 `CLOSED`。已付款附渠道交易号、金额、币种和付款时间 |
| `close` | Java → `POST /mock/v1/trades/{paymentNo}/close` | 关单与扣款在 Mock 侧互斥。已扣款返回 `PAID`，交由青鸟支付确认入口处理 |
| `verifyNotification` | Mock → Java `POST /notify/payment/mock` | 校验签名、通知时间和业务字段，复用主动查单的支付确认入口 |

### 金额、签名与重试

- **金额。** Java `InitiatePayment.amount()` 的单位是元，适配时用 `amount.movePointRight(2).longValueExact()` 转成分。首版使用 `CNY`，例如 ¥25.80 传 `2580`。重复发起沿用同一 `paymentNo`、金额和截止时间，参数冲突时报错。
- **通知。** 支付成功通知包含 `paymentNo`、`providerTradeNo`、`amountMinor`、`currency`、`paidAt` 和 `status=PAID`。草案约定用 `X-Mock-Timestamp` 传 Unix 秒，`X-Mock-Signature` 传小写十六进制 HMAC-SHA256 摘要。签名输入依次是时间戳 ASCII 字节、一个换行符和原始请求体。测试环境配置 Mock 服务地址、签名密钥和时间窗口。
- **幂等。** Java 验签后核对本地支付单号、渠道、金额和币种。业务确认提交后才返回成功响应，通知超时可重试。收银台跳转回页面后，由青鸟查询本地支付结果。

## 代码入口

| 路径 | 内容 |
| --- | --- |
| [dataset/](dataset/) | 美团运单读取 |
| [protocol/](protocol/) | 场景、动作、观察和校验 |
| [behavior.go](behavior.go) | 角色决策和时钟接口 |
| [identity.go](identity.go) | 账号准备、身份映射、Mock 开户余额 |
| [ports.go](ports.go) | 动作执行、状态读取及结果核验 |
