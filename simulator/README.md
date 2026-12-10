# 青鸟外卖模拟器

面向青鸟外卖测试环境的 Go 模块，用于模拟客户、商家和骑手的履约行为。目标链路从客户下单和付款开始，经过商家接单出餐、骑手取送，最后由客户确认收货。

## 当前进度

当前版本包含核心协议和接口，包括场景、时钟、角色决策、动作、业务观察、回执、账号准备及身份绑定。调度器、角色行为实现、Mock 收银台和青鸟业务接口适配均在待实现阶段。

## Mock 支付与测试余额

**支付模式为 Mock，现阶段已定义协议。** 开跑前可为测试买家配置开户余额，按币种最小单位存储，例如 `CNY` 的 `10000` 分等于 ¥100.00。商家和骑手按角色准备测试账号，余额随结算场景设计。

计划中的支付流程如下。

1. 测试买家通过青鸟发起支付，生成平台支付单。
2. 模拟器使用该买家的 Mock 钱包完成收银台确认。Mock 按原支付单号校验金额和币种，同一支付单最多扣款一次。余额不足返回支付失败，余额保持原值。
3. 青鸟通过 Mock 通知或查询确认支付，推进订单到待商家接单。模拟器观察到这个状态后再安排商家接单。

账号与钱包按运行和角色隔离。运行时适配器按账号绑定读取凭证引用。Mock 扣款使用测试余额。

## Java 端接入 Mock 支付

在青鸟的支付网关中注册 `MockPaymentGateway`，`channel()` 返回 `PayChannel.MOCK`。测试配置提供 Mock 服务地址和通知签名密钥。现有 Java 接口已有 `channel()`、`initiate(InitiatePayment)`，`query`、`close` 和 `verifyNotification` 是后续接入时补齐的方法。下表中的路由同样是对接草案。

| Java 侧动作 | 规划中的 HTTP 交互 | 数据约定 |
| --- | --- | --- |
| `initiate` | Java → `POST /mock/v1/trades` | 传 `paymentNo`、`amountMinor`、`currency`、`subject`、`expiresAt`。Mock 返回 `paymentNo` 和 `checkoutUrl`，Java 组装 `PaymentAction(REDIRECT, checkoutUrl)` |
| `query` | Java → `GET /mock/v1/trades/{paymentNo}` | 查询 `PENDING`、`PAID` 或 `CLOSED`。已支付时附渠道交易号、金额、币种和付款时间 |
| `close` | Java → `POST /mock/v1/trades/{paymentNo}/close` | 待付交易可关单。已扣款时返回 `PAID`，Java 按既有支付确认流程核验。关单与扣款在 Mock 侧互斥 |
| `verifyNotification` | Mock → Java `POST /notify/payment/mock` | Java 校验签名和通知时间，随后核对本地支付单号、渠道、金额与币种。通知和主动查单复用同一个支付确认入口 |

`InitiatePayment.amount()` 的单位是人民币元，适配器用 `amount.movePointRight(2).longValueExact()` 转为分，币种首版固定为 `CNY`。例如 `25.80` 元传 `2580`。支付单号由 Java 生成，发起、查单、通知和关单沿用该编号。重复发起沿用原金额及截止时间，参数有冲突时返回业务错误。

余额由 Mock 服务维护。模拟客户带着自己的测试付款身份操作 `checkoutUrl`，Java 支付服务保存业务支付单并等待通知或查单结果。测试回调的支付成功数据至少包含 `paymentNo`、`providerTradeNo`、`amountMinor`、`currency`、`paidAt` 和 `status=PAID`。草案约定 Mock 通过 `X-Mock-Timestamp` 传 Unix 秒，`X-Mock-Signature` 传小写十六进制摘要。签名输入为时间戳的 ASCII 字节、一个换行符和原始请求体，使用测试密钥计算 HMAC-SHA256。Java 使用原始请求体、签名和配置的时间窗口验签。业务确认提交后返回成功响应，通知超时可重试，同一支付单只推进一次订单。收银台跳转后由青鸟查询支付结果。

## 代码入口

| 文件 | 职责 |
| --- | --- |
| [protocol](protocol/) | 场景、角色状态、动作、观察与回执 |
| [behavior.go](behavior.go) | 三端角色决策与时钟接口 |
| [identity.go](identity.go) | 测试账号开通、身份绑定及 Mock 开户余额 |
| [ports.go](ports.go) | 动作执行、业务状态读取与结果核验接口 |

## 本地检查

使用 Go 1.26 或更新版本。在本目录运行以下命令，验证三端正常轨迹、未支付接单、旧指派取货和 Mock 钱包开户数据。测试使用协议快照，支付扣款与通知留待对接后验收。

```sh
go test ./...
go vet ./...
```
