<h1 align="center">青鸟外卖</h1>

<p align="center">面向单店商家的订单管理与配送履约项目</p>

<p align="center">
  <a href="#项目介绍">项目介绍</a> ·
  <a href="#核心特性">核心特性</a> ·
  <a href="#界面预览">界面预览</a> ·
  <a href="#项目架构">项目架构</a> ·
  <a href="#快速开始">快速开始</a> ·
  <a href="https://github.com/Yukk1o/qingniao-takeout/wiki">改造笔记</a> ·
  <a href="#开发进度">开发进度</a>
</p>

## 项目介绍

青鸟外卖基于课程版「苍穹外卖」改造，包含 Java 后端和 Vue 商家管理端。当前阶段聚焦单店订单履约，从门店接单、后厨出餐，到取餐、送达和收货确认。仓库自带 Docker Compose 测试环境和演示订单，可以直接体验这段流程。

## 核心特性

| 功能 | 实现 |
| --- | --- |
| 商家管理 | 支持员工、分类、菜品、套餐和订单管理。 |
| 订单状态机 | 用状态与事件定义合法流转。接单、出餐、配送和收货通过数据库条件更新，避免并发操作覆盖同一次状态变更。 [订单规则](sky-server/src/main/java/com/sky/business/order/state/OrderRules.java) |
| 后厨工作台 | 待出餐订单按接单时间排列，自动更新等待时长。接单满 15 分钟标记超时，确认出餐后进入待取餐队列。 |
| 送达与收货 | 确认送达时记录送达时间。用户可以主动确认收货，定时任务每分钟批量处理已送达满 1 小时的待确认订单。 |
| 可重置测试环境 | Compose 启动管理端、后端、MySQL 和 Redis，自动建表并导入演示数据。 |

## 界面预览

后厨工作台 · 本地演示数据

![待出餐队列按接单时间排序，并标记等待超时订单](docs/images/kitchen-queue.png)

## 项目架构

![商家管理端经 Nginx 访问后台，用户端调用 Spring Boot 接口，后端连接 MySQL 和 Redis](docs/images/project-architecture.svg)

### 订单履约

![从待接单开始，经接单、出餐、取餐、送达，最后由用户确认或系统自动确认完成](docs/images/order-fulfillment.svg)

### 技术栈

| 层级 | 技术 |
| --- | --- |
| 后端 | Java 25、Spring Boot 4.2.0、MyBatis-Flex 1.11.8、MyBatis XML、Maven |
| 前端 | Vue 2、TypeScript、Element UI，使用 Node.js 22 构建 |
| 数据与部署 | MySQL 8.4、Redis 7.4、Docker Compose、Nginx |

### 项目结构

| 路径 | 作用 |
| --- | --- |
| [`sky-common`](sky-common/) | 通用代码与状态流转基础类 |
| [`sky-pojo`](sky-pojo/) | DTO、VO 和订单状态枚举 |
| [`sky-server`](sky-server/) | 业务接口与持久化，订单域位于 `com.sky.business.order` |
| [`frontend/admin`](frontend/admin/) | 商家管理端 |
| [`db`](db/) | MySQL 表结构、课程样例和演示订单 |

## 快速开始

启动 Docker Engine，在本机运行下列命令。

```sh
git clone https://github.com/Yukk1o/qingniao-takeout.git
cd qingniao-takeout
docker compose up -d --build --wait
```

| 用途 | 本机地址与配置 |
| --- | --- |
| 商家管理端 | [http://127.0.0.1:18081](http://127.0.0.1:18081)，测试账号 `admin` / `123456` |
| 后端接口 | `http://127.0.0.1:18080`，可通过 `GET /user/shop/status` 检查服务 |
| MySQL | `127.0.0.1:13306`，库 `sky_take_out_test`，测试账号 `sky_test` / `sky-test-db` |

MySQL 和 Redis 使用临时存储，停止或重建对应容器会清除当轮数据。要恢复初始样例，从仓库根目录执行 `docker compose up -d --build --force-recreate --wait`。只重启后端可保留当轮数据。

### 演示订单

1. 登录管理端，在「订单管理 → 待接单」找到样例单 `900002`。它由初始化脚本预置为已付款。
2. 接单后到「待出餐」确认出餐，再到「待取餐」确认取餐。
3. 在「配送中」确认送达，在「全部订单」打开详情，查看送达时间和「已送达，待确认」状态。
4. 当前订单的登录用户可以通过 `PUT /user/order/confirm-receipt/{id}` 确认收货，也可用送达超过 1 小时的测试数据验证定时任务。

样例单 `900001` 初始化为待付款，用于观察未支付订单的处理。

<details>
<summary>IDEA、远程 Docker 与本地开发</summary>

IDEA 的 Docker Compose 运行配置使用 [compose.yaml](compose.yaml)，项目名填写 `sky-platform-test`。端口默认只监听 Docker 宿主机的回环地址。连接远程宿主机时，可通过 SSH 转发所需端口。

```sh
ssh -N -L 18081:127.0.0.1:18081 -L 18080:127.0.0.1:18080 -L 13306:127.0.0.1:13306 用户名@服务器地址
```

可用 `SKY_TEST_WEB_PORT`、`SKY_TEST_API_PORT`、`SKY_TEST_DB_PORT` 和 `SKY_TEST_DB_PASSWORD` 覆盖测试配置。

本地构建后端使用 `mvn -pl sky-server -am -DskipTests package`。运行时可通过环境变量或 Git 忽略的 `config/sky-platform.local.yml` 提供 `dev` 配置。Docker 测试环境使用单独的 `compose` 配置。 [后端 Dockerfile](Dockerfile) · [前端 Dockerfile](frontend/admin/Dockerfile)

</details>

## 开发进度

| S01 交付项 | 进度 |
| --- | --- |
| 订单履约、后厨出餐和收货确认 | 已实现，可用样例订单演示 |
| 支付与超时取消并发验收 | 待实现。先接 Mock 策略，再用支付宝沙箱验证支付通知、查单和关单。 [Issue #1](https://github.com/Yukk1o/qingniao-takeout/issues/1) |
