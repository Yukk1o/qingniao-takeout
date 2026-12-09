<template>
  <div class="dashboard-container">
    <TabChange
      :order-statics="orderStatics"
      :active-status="orderStatus"
      @tabChange="change"
    />
    <div class="container" :class="{ hContainer: tableData.length }">
      <!-- 搜索项 -->
      <div class="tableBar">
        <label style="margin-right: 10px">订单号：</label>
        <el-input
          v-model="input"
          placeholder="请填写订单号"
          style="width: 15%"
          clearable
          @clear="init(orderStatus)"
          @keyup.enter.native="initFun(orderStatus)"
        />
        <label style="margin-left: 20px">手机号：</label>
        <el-input
          v-model="phone"
          placeholder="请填写手机号"
          style="width: 15%"
          clearable
          @clear="init(orderStatus)"
          @keyup.enter.native="initFun(orderStatus)"
        />
        <label style="margin-left: 20px">下单时间：</label>
        <el-date-picker
          v-model="valueTime"
          clearable
          value-format="yyyy-MM-dd HH:mm:ss"
          range-separator="至"
          :default-time="['00:00:00', '23:59:59']"
          type="daterange"
          start-placeholder="开始日期"
          end-placeholder="结束日期"
          style="width: 25%; margin-left: 10px"
          @clear="init(orderStatus)"
        />
        <el-button class="normal-btn continue" @click="init(orderStatus, true)">
          查询
        </el-button>
      </div>
      <el-table
        v-if="tableData.length"
        :data="tableData"
        stripe
        class="tableBox"
      >
        <el-table-column key="number" prop="number" label="订单号" />
        <el-table-column
          v-if="isActiveOrderFilter"
          key="orderDishes"
          prop="orderDishes"
          label="订单菜品"
        />
        <el-table-column
          v-if="isKitchenQueue"
          key="acceptTime"
          label="接单时间"
          min-width="145"
        >
          <template slot-scope="{ row }">
            {{ row.acceptTime || '未记录' }}
          </template>
        </el-table-column>
        <el-table-column
          v-if="isKitchenQueue"
          key="kitchenWait"
          label="等待时长"
          min-width="145"
        >
          <template slot="header">
            <span :title="'接单满 ' + kitchenTimeoutMinutes + ' 分钟标记超时'">等待时长</span>
          </template>
          <template slot-scope="{ row }">
            <div class="kitchen-wait">
              <span>{{ kitchenWaitLabel(row.secondsSinceAccepted) }}</span>
              <el-tag v-if="isKitchenWaitOverdue(row.secondsSinceAccepted)" size="mini" type="danger">
                超时
              </el-tag>
            </div>
          </template>
        </el-table-column>
        <el-table-column
          v-if="orderStatus === null"
          key="status"
          prop="status"
          label="订单状态"
        >
          <template slot-scope="{ row }">
            <span>{{ orderStatusLabel(row.status) }}</span>
          </template>
        </el-table-column>
        <el-table-column
          v-if="[null, orderStates.COMPLETED, orderStates.CANCELLED].includes(orderStatus)"
          key="consignee"
          prop="consignee"
          label="用户名"
          show-overflow-tooltip
        />
        <el-table-column
          v-if="[null, orderStates.COMPLETED, orderStates.CANCELLED].includes(orderStatus)"
          key="phone"
          prop="phone"
          label="手机号"
        />
        <el-table-column
          v-if="!isKitchenQueue"
          key="address"
          prop="address"
          label="地址"
          :class-name="orderStatus === orderStates.CANCELLED ? 'address' : ''"
        />
        <el-table-column
          v-if="[null, orderStates.CANCELLED].includes(orderStatus)"
          key="orderTime"
          prop="orderTime"
          label="下单时间"
          class-name="orderTime"
          min-width="110"
        />
        <el-table-column
          v-if="orderStatus === orderStates.CANCELLED"
          key="cancelTime"
          prop="cancelTime"
          class-name="cancelTime"
          label="取消时间"
          min-width="110"
        />
        <el-table-column
          v-if="orderStatus === orderStates.CANCELLED"
          key="cancelReason"
          prop="cancelReason"
          label="取消原因"
          class-name="cancelReason"
          :min-width="orderStatus === orderStates.CANCELLED ? 80 : 'auto'"
        />
        <el-table-column
          v-if="orderStatus === orderStates.COMPLETED"
          key="deliveryTime"
          prop="deliveryTime"
          label="送达时间"
        />
        <el-table-column
          v-if="isActiveOrderFilter"
          key="estimatedDeliveryTime"
          prop="estimatedDeliveryTime"
          label="预计送达时间"
          min-width="110"
        />
        <el-table-column
          v-if="[null, orderStates.PENDING_ACCEPTANCE, orderStates.COMPLETED].includes(orderStatus)"
          key="amount"
          prop="amount"
          label="实收金额"
          align="center"
        >
          <template slot-scope="{ row }">
            <span>￥{{ (row.amount.toFixed(2) * 100) / 100 }}</span>
          </template>
        </el-table-column>
        <el-table-column
          v-if="isActiveOrderFilter || orderStatus === orderStates.COMPLETED"
          key="remark"
          prop="remark"
          label="备注"
          align="center"
        />
        <el-table-column
          v-if="isActiveOrderFilter"
          key="tablewareNumber"
          prop="tablewareNumber"
          label="餐具数量"
          align="center"
          min-width="80"
        />
        <el-table-column
          prop="btn"
          label="操作"
          align="center"
          :class-name="orderStatus === null ? 'operate' : 'otherOperate'"
          :min-width="
            isActiveOrderFilter
              ? 130
              : orderStatus === null
              ? 140
              : 'auto'
          "
        >
          <template slot-scope="{ row }">
            <!-- <el-divider direction="vertical" /> -->
            <div class="before">
              <el-button
                v-if="orderStatusOf(row.status) === orderStates.PENDING_ACCEPTANCE"
                type="text"
                class="blueBug"
                @click="orderAccept(row), (isTableOperateBtn = true)"
              >
                接单
              </el-button>
              <el-button
                v-if="orderStatusOf(row.status) === orderStates.ACCEPTED"
                type="text"
                class="blueBug"
                @click="advanceFulfillment('food-ready', row.id)"
              >
                确认出餐
              </el-button>
              <el-button
                v-else-if="orderStatusOf(row.status) === orderStates.READY_FOR_PICKUP"
                type="text"
                class="blueBug"
                @click="advanceFulfillment('delivery', row.id)"
              >
                确认取餐
              </el-button>
              <el-button
                v-else-if="orderStatusOf(row.status) === orderStates.DELIVERING"
                type="text"
                class="blueBug"
                @click="advanceFulfillment('delivered', row.id)"
              >
                确认送达
              </el-button>
            </div>
            <div class="middle">
              <el-button
                v-if="orderStatusOf(row.status) === orderStates.PENDING_ACCEPTANCE"
                type="text"
                class="delBut"
                @click="orderReject(row), (isTableOperateBtn = true)"
              >
                拒单
              </el-button>
              <el-button
                v-if="canCancel(row.status)"
                type="text"
                class="delBut"
                @click="cancelOrder(row)"
              >
                取消
              </el-button>
            </div>
            <div class="after">
              <el-button
                type="text"
                class="blueBug non"
                @click="goDetail(row.id, row.status, row)"
              >
                查看
              </el-button>
            </div>
          </template>
        </el-table-column>
      </el-table>
      <Empty v-else :is-search="isSearch" />
      <el-pagination
        v-if="counts > 10"
        class="pageList"
        :page-sizes="[10, 20, 30, 40]"
        :current-page="page"
        :page-size="pageSize"
        layout="total, sizes, prev, pager, next, jumper"
        :total="counts"
        @size-change="handleSizeChange"
        @current-change="handleCurrentChange"
      />
    </div>

    <!-- 查看弹框部分 -->
    <el-dialog
      title="订单信息"
      :visible.sync="dialogVisible"
      width="53%"
      :before-close="handleClose"
      class="order-dialog"
    >
      <el-scrollbar style="height: 100%">
        <div class="order-top">
          <div>
            <div style="display: inline-block">
              <label style="font-size: 16px">订单号：</label>
              <div class="order-num">
                {{ diaForm.number }}
              </div>
            </div>
            <div
              style="display: inline-block"
              class="order-status"
              :class="{ status3: detailInFulfillment }"
            >
              {{ detailStatusLabel }}
            </div>
          </div>
          <p><label>下单时间：</label>{{ diaForm.orderTime }}</p>
        </div>

        <div class="order-middle">
          <div class="user-info">
            <div class="user-info-box">
              <div class="user-name">
                <label>用户名：</label>
                <span>{{ diaForm.consignee }}</span>
              </div>
              <div class="user-phone">
                <label>手机号：</label>
                <span>{{ diaForm.phone }}</span>
              </div>
              <div
                v-if="detailHasDeliveryTime"
                class="user-getTime"
              >
                <label>{{
                  detailHasArrived ? '送达时间：' : '预计送达时间：'
                }}</label>
                <span>{{
                  detailHasArrived
                    ? diaForm.deliveryTime
                    : diaForm.estimatedDeliveryTime
                }}</span>
              </div>
              <div class="user-address">
                <label>地址：</label>
                <span>{{ diaForm.address }}</span>
              </div>
            </div>
            <div
              class="user-remark"
              :class="{ orderCancel: detailStatus === orderStates.CANCELLED }"
            >
              <div>{{ detailStatus === orderStates.CANCELLED ? '取消原因' : '备注' }}</div>
              <span>{{
                detailStatus === orderStates.CANCELLED
                  ? diaForm.cancelReason || diaForm.rejectionReason
                  : diaForm.remark
              }}</span>
            </div>
          </div>

          <div class="dish-info">
            <div class="dish-label">菜品</div>
            <div class="dish-list">
              <div
                v-for="(item, index) in diaForm.orderDetailList"
                :key="index"
                class="dish-item"
              >
                <div class="dish-item-box">
                  <span class="dish-name">{{ item.name }}</span>
                  <span class="dish-num">x{{ item.number }}</span>
                </div>
                <span class="dish-price"
                  >￥{{ item.amount ? item.amount.toFixed(2) : '' }}</span
                >
              </div>
            </div>
            <div class="dish-all-amount">
              <label>菜品小计</label>
              <span
                >￥{{
                  (diaForm.amount - 6 - diaForm.packAmount).toFixed(2)
                }}</span
              >
            </div>
          </div>
        </div>

        <div class="order-bottom">
          <div class="amount-info">
            <div class="amount-label">费用</div>
            <div class="amount-list">
              <div class="dish-amount">
                <span class="amount-name">菜品小计：</span>
                <span class="amount-price"
                  >￥{{
                    ((diaForm.amount - 6 - diaForm.packAmount).toFixed(2) *
                      100) /
                    100
                  }}</span
                >
              </div>
              <div class="send-amount">
                <span class="amount-name">派送费：</span>
                <span class="amount-price">￥{{ 6 }}</span>
              </div>
              <div class="package-amount">
                <span class="amount-name">打包费：</span>
                <span class="amount-price"
                  >￥{{
                    diaForm.packAmount
                      ? (diaForm.packAmount.toFixed(2) * 100) / 100
                      : ''
                  }}</span
                >
              </div>
              <div class="all-amount">
                <span class="amount-name">合计：</span>
                <span class="amount-price"
                  >￥{{
                    diaForm.amount
                      ? (diaForm.amount.toFixed(2) * 100) / 100
                      : ''
                  }}</span
                >
              </div>
              <div class="pay-type">
                <span class="pay-name">支付渠道：</span>
                <span class="pay-value">{{
                  diaForm.payMethod === 1 ? '微信支付' : '支付宝支付'
                }}</span>
              </div>
              <div class="pay-time">
                <span class="pay-name">支付时间：</span>
                <span class="pay-value">{{ diaForm.checkoutTime }}</span>
              </div>
            </div>
          </div>
        </div>
      </el-scrollbar>
      <span v-if="detailStatus !== orderStates.CANCELLED" slot="footer" class="dialog-footer">
        <el-checkbox
          v-if="detailStatus === orderStates.PENDING_ACCEPTANCE && orderStatus === orderStates.PENDING_ACCEPTANCE"
          v-model="isAutoNext"
          >处理完自动跳转下一条</el-checkbox
        >
        <el-button
          v-if="detailStatus === orderStates.PENDING_ACCEPTANCE"
          @click="orderReject(row), (isTableOperateBtn = false)"
          >拒 单</el-button
        >
        <el-button
          v-if="detailStatus === orderStates.PENDING_ACCEPTANCE"
          type="primary"
          @click="orderAccept(row), (isTableOperateBtn = false)"
          >接 单</el-button
        >

        <el-button
          v-if="detailStatus !== orderStates.PENDING_ACCEPTANCE"
          @click="dialogVisible = false"
          >返 回</el-button
        >
        <el-button
          v-if="detailStatus === orderStates.ACCEPTED"
          type="primary"
          @click="advanceFulfillment('food-ready', row.id)"
          >确认出餐</el-button
        >
        <el-button
          v-else-if="detailStatus === orderStates.READY_FOR_PICKUP"
          type="primary"
          @click="advanceFulfillment('delivery', row.id)"
          >确认取餐</el-button
        >
        <el-button
          v-else-if="detailStatus === orderStates.DELIVERING"
          type="primary"
          @click="advanceFulfillment('delivered', row.id)"
          >确认送达</el-button
        >
        <el-button
          v-if="detailStatus === orderStates.PENDING_PAYMENT"
          type="primary"
          @click="cancelOrder(row)"
          >取消订单</el-button
        >
      </span>
    </el-dialog>
    <!-- 拒单，取消弹窗 -->
    <el-dialog
      :title="cancelDialogTitle + '原因'"
      :visible.sync="cancelDialogVisible"
      width="42%"
      :before-close="() => ((cancelDialogVisible = false), (cancelReason = ''))"
      class="cancelDialog"
    >
      <el-form label-width="90px">
        <el-form-item :label="cancelDialogTitle + '原因：'">
          <el-select
            v-model="cancelReason"
            :placeholder="'请选择' + cancelDialogTitle + '原因'"
          >
            <el-option
              v-for="(item, index) in cancelDialogTitle === '取消'
                ? cancelrReasonList
                : cancelOrderReasonList"
              :key="index"
              :label="item.label"
              :value="item.label"
            />
          </el-select>
        </el-form-item>
        <el-form-item v-if="cancelReason === '自定义原因'" label="原因：">
          <el-input
            v-model.trim="remark"
            type="textarea"
            :placeholder="'请填写您' + cancelDialogTitle + '的原因（限20字内）'"
            maxlength="20"
          />
        </el-form-item>
      </el-form>
      <span slot="footer" class="dialog-footer">
        <el-button @click=";(cancelDialogVisible = false), (cancelReason = '')"
          >取 消</el-button
        >
        <el-button type="primary" @click="confirmCancel">确 定</el-button>
      </span>
    </el-dialog>
  </div>
</template>

<script lang="ts">
import { Component, Vue } from 'vue-property-decorator'
import HeadLable from '@/components/HeadLable/index.vue'
import InputAutoComplete from '@/components/InputAutoComplete/index.vue'
import TabChange from './tabChange.vue'
import Empty from '@/components/Empty/index.vue'
import {
  getOrderDetailPage,
  queryOrderDetailById,
  OrderFulfillmentAction,
  updateOrderFulfillment,
  orderCancel,
  orderReject,
  orderAccept,
  getOrderListBy,
} from '@/api/order'
import {
  OrderStatus,
  resolveOrderStatus,
  getOrderStatusLabel,
  canCancelOrder,
} from '@/utils/orderStatus'

@Component({
  components: {
    HeadLable,
    InputAutoComplete,
    TabChange,
    Empty,
  },
})
export default class extends Vue {
  private orderStatics = {}
  private row = {}
  private isAutoNext = true
  private isTableOperateBtn = true
  private currentPageIndex = 0 //记录查看详情数据的index
  private orderId = '' //订单号
  private input = '' //搜索条件的订单号
  private phone = '' //搜索条件的手机号
  private valueTime = []
  private dialogVisible = false //详情弹窗
  private cancelDialogVisible = false //取消，拒单弹窗
  private cancelDialogTitle = '' //取消，拒绝弹窗标题
  private cancelReason = ''
  private remark = '' //自定义原因
  private counts: number = 0
  private page: number = 1
  private pageSize: number = 10
  private tableData = []
  private readonly kitchenTimeoutMinutes = 15
  private kitchenClock = Date.now()
  private ordersLoadedAt = this.kitchenClock
  private kitchenClockTimer = 0
  private diaForm = []
  private isSearch: boolean = false
  private orderStatus: OrderStatus | null = null
  private dialogOrderStatus: unknown = null
  private readonly orderStates = OrderStatus
  private readonly orderStatusOf = resolveOrderStatus
  private readonly orderStatusLabel = getOrderStatusLabel
  private readonly canCancel = canCancelOrder
  private cancelOrderReasonList = [
    {
      value: 1,
      label: '订单量较多，暂时无法接单',
    },
    {
      value: 2,
      label: '菜品已销售完，暂时无法接单',
    },
    {
      value: 3,
      label: '餐厅已打烊，暂时无法接单',
    },
    {
      value: 0,
      label: '自定义原因',
    },
  ]

  private cancelrReasonList = [
    {
      value: 1,
      label: '订单量较多，暂时无法接单',
    },
    {
      value: 2,
      label: '菜品已销售完，暂时无法接单',
    },
    {
      value: 3,
      label: '骑手不足无法配送',
    },
    {
      value: 4,
      label: '客户电话取消',
    },
    {
      value: 0,
      label: '自定义原因',
    },
  ]

  get isKitchenQueue() {
    return this.orderStatus === OrderStatus.ACCEPTED
  }

  private kitchenWaitMinutes(waitingSeconds: number | null) {
    if (waitingSeconds == null) return null
    const elapsedSeconds = Math.max(0, (this.kitchenClock - this.ordersLoadedAt) / 1000)
    return Math.floor((waitingSeconds + elapsedSeconds) / 60)
  }

  private kitchenWaitLabel(waitingSeconds: number | null) {
    const minutes = this.kitchenWaitMinutes(waitingSeconds)
    if (minutes == null) return '—'
    if (minutes < 60) return minutes + ' 分钟'
    return Math.floor(minutes / 60) + ' 小时 ' + minutes % 60 + ' 分钟'
  }

  private isKitchenWaitOverdue(waitingSeconds: number | null) {
    const minutes = this.kitchenWaitMinutes(waitingSeconds)
    return minutes != null && minutes >= this.kitchenTimeoutMinutes
  }

  get isActiveOrderFilter() {
    return [
      OrderStatus.PENDING_ACCEPTANCE,
      OrderStatus.ACCEPTED,
      OrderStatus.READY_FOR_PICKUP,
      OrderStatus.DELIVERING,
    ].includes(this.orderStatus)
  }

  get detailStatus() {
    return resolveOrderStatus(this.dialogOrderStatus)
  }

  get detailStatusLabel() {
    return this.dialogOrderStatus == null ? '—' : getOrderStatusLabel(this.dialogOrderStatus)
  }

  get detailInFulfillment() {
    return [
      OrderStatus.ACCEPTED,
      OrderStatus.READY_FOR_PICKUP,
      OrderStatus.DELIVERING,
    ].includes(this.detailStatus)
  }

  get detailHasDeliveryTime() {
    return this.detailStatus !== null && ![
      OrderStatus.PENDING_PAYMENT,
      OrderStatus.CANCELLED,
    ].includes(this.detailStatus)
  }

  get detailHasArrived() {
    return [OrderStatus.DELIVERED, OrderStatus.COMPLETED].includes(this.detailStatus)
  }

  created() {
    this.init(resolveOrderStatus(this.$route.query.status))
  }

  mounted() {
    this.kitchenClockTimer = window.setInterval(() => {
      if (this.isKitchenQueue) this.kitchenClock = Date.now()
    }, 15000)

    //如果有值说明是消息通知点击进来的
    if (
      this.$route.query.orderId &&
      this.$route.query.orderId !== 'undefined'
    ) {
      this.goDetail(this.$route.query.orderId)
    }
  }

  beforeDestroy() {
    window.clearInterval(this.kitchenClockTimer)
  }

  initFun(orderStatus: OrderStatus | null) {
    this.page = 1
    this.init(orderStatus)
  }

  change(status: OrderStatus | null) {
    if (status === this.orderStatus) return
    this.page = 1
    this.input = ''
    this.phone = ''
    this.valueTime = []
    this.dialogOrderStatus = null
    if (this.$route.fullPath !== '/order') this.$router.push('/order')
    this.init(status)
  }

  refreshOrderStatistics() {
    getOrderListBy({})
      .then((res) => {
        if (res.data.code === 1) {
          this.orderStatics = res.data.data
        } else {
          this.$message.error(res.data.msg)
        }
      })
      .catch((err) => {
        this.$message.error('请求出错了：' + err.message)
      })
  }

  init(status: OrderStatus | null, isSearch = false) {
    this.orderStatus = status
    this.isSearch = isSearch
    const params = {
      page: this.page,
      pageSize: this.pageSize,
      number: this.input || undefined,
      phone: this.phone || undefined,
      beginTime:
        this.valueTime && this.valueTime.length > 0
          ? this.valueTime[0]
          : undefined,
      endTime:
        this.valueTime && this.valueTime.length > 0
          ? this.valueTime[1]
          : undefined,
      status,
    }
    getOrderDetailPage(params)
      .then((res) => {
        if (this.orderStatus !== status || this.page !== params.page || this.pageSize !== params.pageSize) return
        if (res.data.code === 1) {
          const { records, total } = res.data.data
          const lastPage = Math.max(1, Math.ceil(total / params.pageSize))
          if (params.page > lastPage) {
            this.page = lastPage
            this.init(status, isSearch)
            return
          }
          this.ordersLoadedAt = Date.now()
          this.kitchenClock = this.ordersLoadedAt
          this.tableData = records
          this.counts = Number(total)
          this.refreshOrderStatistics()
          if (
            this.detailStatus === OrderStatus.PENDING_ACCEPTANCE &&
            this.orderStatus === OrderStatus.PENDING_ACCEPTANCE &&
            this.isAutoNext &&
            !this.isTableOperateBtn &&
            res.data.data.records.length > 0
          ) {
            const row = res.data.data.records[0]
            this.goDetail(row.id, row.status, row)
          } else {
            return null
          }
        } else {
          this.$message.error(res.data.msg)
        }
      })
      .catch((err) => {
        this.$message.error('请求出错了：' + err.message)
      })
  }


  // 查看详情
  async goDetail(id: any, status: unknown = null, row?: any) {
    this.orderId = id
    this.row = { id }
    this.diaForm = []
    this.dialogOrderStatus = null
    this.dialogVisible = true
    try {
      const { data } = await queryOrderDetailById({ orderId: id })
      if (!this.dialogVisible || this.orderId !== id) return
      if (data.code !== 1 || !data.data) {
        this.dialogVisible = false
        this.$message.error(data.msg || '无法加载订单详情')
        return
      }
      this.diaForm = data.data
      this.dialogOrderStatus = data.data.status == null ? status : data.data.status
      this.row = { ...row, id, status: this.dialogOrderStatus }
      if (this.$route.query.orderId) {
        this.$router.push('/order')
      }
    } catch (err) {
      if (!this.dialogVisible || this.orderId !== id) return
      this.dialogVisible = false
      this.$message.error('请求出错了：' + err.message)
    }
  }

  //打开拒单弹窗
  orderReject(row: any) {
    this.cancelDialogVisible = true
    this.orderId = row.id
    this.dialogOrderStatus = row.status
    this.cancelDialogTitle = '拒绝'
    this.dialogVisible = false
    this.cancelReason = ''
  }

  //接单
  orderAccept(row: any) {
    this.orderId = row.id
    this.dialogOrderStatus = row.status
    orderAccept(this.orderId)
      .then((res) => {
        if (res.data.code === 1) {
          this.$message.success('操作成功')
          this.orderId = ''

          this.dialogVisible = false
          this.init(this.orderStatus)
        } else {
          this.$message.error(res.data.msg)
        }
      })
      .catch((err) => {
        this.$message.error('请求出错了：' + err.message)
      })
  }

  //打开取消订单弹窗
  cancelOrder(row: any) {
    this.cancelDialogVisible = true
    this.orderId = row.id
    this.dialogOrderStatus = row.status
    this.cancelDialogTitle = '取消'
    this.dialogVisible = false
    this.cancelReason = ''
  }

  //确认取消或拒绝订单并填写原因
  confirmCancel(type) {
    if (!this.cancelReason) {
      return this.$message.error(`请选择${this.cancelDialogTitle}原因`)
    } else if (this.cancelReason === '自定义原因' && !this.remark) {
      return this.$message.error(`请输入${this.cancelDialogTitle}原因`)
    }

    ;(this.cancelDialogTitle === '取消' ? orderCancel : orderReject)({
      id: this.orderId,
      // eslint-disable-next-line standard/computed-property-even-spacing
      [this.cancelDialogTitle === '取消' ? 'cancelReason' : 'rejectionReason']:
        this.cancelReason === '自定义原因' ? this.remark : this.cancelReason,
    })
      .then((res) => {
        if (res.data.code === 1) {
          this.$message.success('操作成功')
          this.cancelDialogVisible = false
          this.orderId = ''

          this.init(this.orderStatus)
        } else {
          this.$message.error(res.data.msg)
        }
      })
      .catch((err) => {
        this.$message.error('请求出错了：' + err.message)
      })
  }

  advanceFulfillment(action: OrderFulfillmentAction, id: number | string) {
    updateOrderFulfillment(action, id)
      .then((res) => {
        if (res.data.code === 1) {
          this.$message.success('操作成功')
          this.orderId = ''

          this.dialogVisible = false
          this.init(this.orderStatus)
        } else {
          this.$message.error(res.data.msg)
        }
      })
      .catch((err) => {
        this.$message.error('请求出错了：' + err.message)
      })
  }

  handleClose() {
    this.dialogVisible = false
  }

  private handleSizeChange(val: any) {
    this.pageSize = val
    this.init(this.orderStatus)
  }

  private handleCurrentChange(page: number) {
    if (page === this.page) return
    this.page = page
    this.init(this.orderStatus)
  }
}
</script>

<style lang="scss" scoped>
.kitchen-wait {
  display: flex;
  align-items: center;
  gap: 6px;
  flex-wrap: wrap;
  font-variant-numeric: tabular-nums;
}

.dashboard {
  &-container {
    margin: 30px;
    // height: 100%;
    min-height: 700px;
    .container {
      background: #fff;
      position: relative;
      z-index: 1;
      padding: 30px 28px;
      border-radius: 4px;
      // min-height: 650px;
      height: calc(100% - 55px);

      .tableBar {
        // display: flex;
        margin-bottom: 20px;
        justify-content: space-between;

        .tableLab {
          span {
            cursor: pointer;
            display: inline-block;
            font-size: 14px;
            padding: 0 20px;
            color: $gray-2;
            border-right: solid 1px $gray-4;
          }
        }
      }

      .tableBox {
        width: 100%;
        border: 1px solid $gray-5;
        border-bottom: 0;
      }

      .pageList {
        text-align: center;
        margin-top: 30px;
      }
      //查询黑色按钮样式
      .normal-btn {
        background: #333333;
        color: white;
        margin-left: 20px;
      }
    }
    .hContainer {
      height: auto !important;
    }
  }
}

.search-btn {
  margin-left: 20px;
}

.info-box {
  margin: -15px -44px 20px;
  p {
    display: flex;
    height: 20px;
    line-height: 20px;
    font-size: 14px;
    font-weight: 400;
    color: #666666;
    text-align: left;
    margin-bottom: 14px;
    &:last-child {
      margin-bottom: 0;
    }
    label {
      width: 100px;
      display: inline-block;
      color: #666;
    }
    .des {
      flex: 1;
      color: #333333;
    }
  }
}

.order-top {
  // height: 80px;
  border-bottom: 1px solid #e7e6e6;
  padding-bottom: 26px;
  padding-left: 22px;
  padding-right: 22px;
  // margin: 0 30px;
  display: flex;
  justify-content: space-between;
  align-items: center;
  .order-status {
    width: 57.25px;
    height: 27px;
    background: #333333;
    border-radius: 13.5px;
    color: white;
    margin-left: 19px;
    text-align: center;
    line-height: 27px;
  }
  .status3 {
    background: #f56c6c;
  }
  p {
    color: #333;
    label {
      color: #666;
    }
  }
  .order-num {
    font-size: 16px;
    color: #2a2929;
    font-weight: bold;
    display: inline-block;
  }
}

.order-middle {
  .user-info {
    min-height: 140px;
    background: #fbfbfa;
    margin-top: 23px;

    padding: 20px 43px;
    color: #333;
    .user-info-box {
      min-height: 55px;
      display: flex;
      flex-wrap: wrap;
      .user-name {
        flex: 67%;
      }
      .user-phone {
        flex: 33%;
      }
      .user-getTime {
        margin-top: 14px;
        flex: 80%;
        label {
          margin-right: 3px;
        }
      }
      label {
        margin-right: 17px;
        color: #666;
      }

      .user-address {
        margin-top: 14px;
        flex: 80%;
        label {
          margin-right: 30px;
        }
      }
    }
    .user-remark {
      min-height: 43px;
      line-height: 43px;
      background: #fffbf0;
      border: 1px solid #fbe396;
      border-radius: 4px;
      margin-top: 10px;
      padding: 6px;
      display: flex;
      align-items: center;
      div {
        display: inline-block;
        min-width: 53px;
        height: 32px;
        background: #fbe396;
        border-radius: 4px;
        text-align: center;
        line-height: 32px;
        color: #333;
        margin-right: 30px;
        // padding: 12px 6px;
      }
      span {
        color: #f2a402;
        line-height: 1.15;
      }
    }
    .orderCancel {
      background: #ffffff;
      border: 1px solid #b6b6b6;

      div {
        padding: 0 10px;
        background-color: #e5e4e4;
      }
      span {
        color: #f56c6c;
      }
    }
  }
  .dish-info {
    // min-height: 180px;
    display: flex;
    flex-wrap: wrap;
    padding: 20px 40px;
    border-bottom: 1px solid #e7e6e6;
    .dish-label {
      color: #666;
    }
    .dish-list {
      flex: 80%;
      display: flex;
      flex-wrap: wrap;
      .dish-item {
        flex: 50%;
        margin-bottom: 14px;
        color: #333;
        .dish-num {
        }
        .dish-item-box {
          display: inline-block;
          width: 120px;
        }
      }
    }
    .dish-label {
      margin-right: 65px;
    }
    .dish-all-amount {
      flex: 1;
      padding-left: 92px;
      margin-top: 10px;
      label {
        color: #333333;
        font-weight: bold;
        margin-right: 5px;
      }
      span {
        color: #f56c6c;
      }
    }
  }
}
.order-bottom {
  .amount-info {
    // min-height: 180px;
    display: flex;
    flex-wrap: wrap;
    padding: 20px 40px;
    padding-bottom: 0px;
    .amount-label {
      color: #666;
      margin-right: 65px;
    }
    .amount-list {
      flex: 80%;
      display: flex;
      flex-wrap: wrap;
      color: #333;
      // height: 65px;
      .dish-amount,
      .package-amount,
      .pay-type {
        display: inline-block;
        width: 300px;
        margin-bottom: 14px;
        flex: 50%;
      }
      .send-amount,
      .all-amount,
      .pay-time {
        display: inline-block;
        flex: 50%;
        padding-left: 10%;
      }
      .package-amount {
        .amount-name {
          margin-right: 14px;
        }
      }
      .all-amount {
        .amount-name {
          margin-right: 24px;
        }
        .amount-price {
          color: #f56c6c;
        }
      }
      .send-amount {
        .amount-name {
          margin-right: 10px;
        }
      }
    }
  }
}
</style>

<style lang="scss">
.dashboard-container {
  .cancelReason {
    padding-left: 40px;
  }
  .cancelTime {
    padding-left: 50px;
  }
  .orderTime {
    padding-left: 50px;
  }
  td.operate .cell {
    .before,
    .middle,
    .after {
      height: 39px;
      width: 48px;
    }
  }
  td.operate .cell,
  td.otherOperate .cell {
    display: flex;
    flex-wrap: nowrap;
    justify-content: center;
  }
  .order-dialog {
    .el-dialog {
      max-height: 764px !important;
      display: flex;
      flex-direction: column;
      margin: 0 !important;
      position: absolute;
      top: 50%;
      left: 50%;
      transform: translate(-50%, -50%);
      max-height: calc(100% - 30px);
      max-width: calc(100% - 30px);
    }
    .el-dialog__body {
      height: 520px !important;
    }
  }
}
.el-dialog__body {
  padding-top: 34px;
  padding-left: 30px;
  padding-right: 30px;
}
.cancelDialog {
  .el-dialog__body {
    padding-left: 64px;
  }
  .el-select,
  .el-textarea {
    width: 293px;
  }
  .el-textarea textarea {
    height: 114px;
  }
}
.el-dialog__footer {
  .el-checkbox {
    float: left;
    margin-left: 40px;
  }
  .el-checkbox__label {
    color: #333333 !important;
  }
}
.empty-box {
  display: flex;
  align-items: center;
  justify-content: center;
  img {
    margin-top: 0 !important;
  }
}
</style>
