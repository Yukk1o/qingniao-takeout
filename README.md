<h1 align="center">青鸟外卖</h1>

<p align="center">从单店订单履约起步的外卖平台改造项目</p>

<p align="center">
  <a href="#项目简介">项目简介</a> ·
  <a href="#界面预览">界面预览</a> ·
  <a href="#快速启动">快速启动</a> ·
  <a href="#已实现功能">已实现功能</a> ·
  <a href="#模拟器">模拟器</a> ·
  <a href="#技术栈与项目结构">技术栈与项目结构</a> ·
  <a href="https://github.com/Yukk1o/qingniao-takeout/wiki">Wiki</a>
</p>

## 项目简介

青鸟外卖基于课程版「苍穹外卖」改造，包含 Java 后端和 Vue 商家管理端。当前可以在单店测试环境体验从接单、后厨出餐、取餐和送达，到用户确认收货的完整履约流程。

## 界面预览

![商家后厨工作台，展示待出餐订单、等待时间和超时提示](https://raw.githubusercontent.com/Yukk1o/qingniao-takeout/5c65a797a4ac0ec6781a5e07a5edfece36f41716/docs/images/kitchen-queue.png)

*后厨工作台 · 演示订单*

## 快速启动

启动 Docker Engine，在本机运行以下命令。Compose 会构建前后端、启动 MySQL 和 Redis，并初始化演示数据。

```sh
git clone https://github.com/Yukk1o/qingniao-takeout.git
cd qingniao-takeout
docker compose up -d --build --wait
```

| 服务 | 本机地址 | 测试配置 |
| --- | --- | --- |
| 商家管理端 | [127.0.0.1:18081](http://127.0.0.1:18081) | `admin` / `123456` |
| Java 后端 | `127.0.0.1:18080` | `GET /user/shop/status` 可检查服务 |
| MySQL | `127.0.0.1:13306` | 数据库 `sky_take_out_test`，账号 `sky_test` / `sky-test-db` |

### 体验一笔订单

1. 登录商家管理端，在「订单管理 → 待接单」找到预置的已付款订单 `900002`。
2. 接单后，在后厨工作台或订单管理中确认出餐。到「待取餐」确认取餐，再在「配送中」确认送达。
3. 在订单详情查看送达时间和「已送达，待确认」。订单所属用户可调用 `PUT /user/order/confirm-receipt/{id}`，送达满 1 小时也会由系统自动确认。

订单 `900001` 是待付款样例。MySQL 和 Redis 使用临时存储，停止或重建对应容器会清除本轮数据。需要恢复演示数据时执行 `docker compose up -d --force-recreate --wait`。

<details>
<summary>IDEA、远程 Docker 与本地开发</summary>

IDEA 的 Docker Compose 运行配置使用 [compose.yaml](compose.yaml)，默认项目名为 `sky-platform-test`。端口默认绑定 Docker 宿主机的回环地址，远程使用时可通过 SSH 转发。

```sh
ssh -N -L 18081:127.0.0.1:18081 -L 18080:127.0.0.1:18080 -L 13306:127.0.0.1:13306 用户名@服务器地址
```

测试端口和数据库密码可通过 `SKY_TEST_WEB_PORT`、`SKY_TEST_API_PORT`、`SKY_TEST_DB_PORT` 和 `SKY_TEST_DB_PASSWORD` 覆盖。

本地构建后端使用 `mvn -pl sky-server -am -DskipTests package`。运行时可通过环境变量或 Git 忽略的 `config/sky-platform.local.yml` 提供 `dev` 配置。Docker 测试环境使用 `compose` 配置。 [后端 Dockerfile](Dockerfile) · [管理端 Dockerfile](frontend/admin/Dockerfile)

</details>

## 已实现功能

| 模块 | 已可体验的能力 |
| --- | --- |
| 商家管理 | 员工、分类、菜品、套餐与订单管理。 |
| 订单状态机 | 支持未支付时主动取消或超时取消，以及接单、出餐、取餐、送达和确认收货。状态变更使用带原状态条件的数据库更新。 [订单流转规则](sky-server/src/main/java/com/sky/business/order/state/OrderRules.java) |
| 后厨工作台 | 按接单时间展示待出餐订单，实时更新等待时长，等待满 15 分钟标记超时。 |
| 送达与收货 | 确认送达时记录时间。用户可主动确认，后台每分钟批量处理送达满 1 小时的待确认订单。 |
| 测试环境 | 通过 Compose 初始化数据库和示例订单，复现接单到收货的流程。 |

[当前部署架构](https://raw.githubusercontent.com/Yukk1o/qingniao-takeout/5c65a797a4ac0ec6781a5e07a5edfece36f41716/docs/images/project-architecture.svg) · [订单履约图](https://raw.githubusercontent.com/Yukk1o/qingniao-takeout/5c65a797a4ac0ec6781a5e07a5edfece36f41716/docs/images/order-fulfillment.svg)

## 模拟器

独立的 Go 测试模块，定义客户、商家和骑手的动作与状态协议，提供账号绑定接口及三端协议测试。支持从美团运单 ZIP 或 CSV 按日期和片区读取下单需求。 [模拟器 README](simulator/README.md)

## 技术栈与项目结构

| 路径 | 用途与技术 |
| --- | --- |
| [sky-server/](sky-server/) | Java 25、Spring Boot 4.2、MyBatis-Flex 与 MyBatis XML。订单域位于 `com.sky.business.order`。 |
| [sky-common/](sky-common/) · [sky-pojo/](sky-pojo/) | 通用组件、状态流转基础类、DTO 和 VO。 |
| [frontend/admin/](frontend/admin/) | Vue 2、TypeScript、Element UI 商家管理端，使用 Node.js 22 构建。 |
| [db/](db/) · [compose.yaml](compose.yaml) | MySQL 8.4 表结构与演示数据。Compose 编排后端、MySQL、Redis 7.4 和 Nginx 管理端。 |

## 改造笔记

订单状态机、并发更新与后厨工作台的设计背景见 [GitHub Wiki](https://github.com/Yukk1o/qingniao-takeout/wiki)。
