<!--  -->
<template>
  <div class="tab-change">
    <div v-for="item in changedOrderList"
         :key="item.value"
         class="tab-item"
         :class="{ active: item.value === activeStatus }"
         @click="$emit('tabChange', item.value)">
      <el-badge :class="{'special-item':item.num<10}"
                class="item"
                :value="item.num > 99 ? '99+' : item.num"
                :hidden="!item.num">
        {{ item.label }}
      </el-badge>
    </div>
  </div>
</template>

<script lang="ts">
import { Vue, Component, Prop } from 'vue-property-decorator'
import { OrderStatus, getOrderStatusLabel } from '@/utils/orderStatus'

@Component({
  name: 'TabChange'
})
export default class extends Vue {
  @Prop({ default: '' }) orderStatics: any
  @Prop({ default: null }) activeStatus!: OrderStatus | null

  get changedOrderList() {
    return [
      {
        label: '全部订单',
        value: null
      },
      {
        label: getOrderStatusLabel(OrderStatus.PENDING_ACCEPTANCE),
        value: OrderStatus.PENDING_ACCEPTANCE,
        num: this.orderStatics.toBeConfirmed
      },
      {
        label: '待出餐',
        value: OrderStatus.ACCEPTED,
        num: this.orderStatics.confirmed
      },
      {
        label: '待取餐',
        value: OrderStatus.READY_FOR_PICKUP,
        num: this.orderStatics.readyForPickup
      },
      {
        label: getOrderStatusLabel(OrderStatus.DELIVERING),
        value: OrderStatus.DELIVERING,
        num: this.orderStatics.deliveryInProgress
      },
      {
        label: getOrderStatusLabel(OrderStatus.COMPLETED),
        value: OrderStatus.COMPLETED
      },
      {
        label: getOrderStatusLabel(OrderStatus.CANCELLED),
        value: OrderStatus.CANCELLED
      }
    ]
  }
}
</script>
<style lang="scss">
.tab-change {
  display: flex;
  border-radius: 4px;
  margin-bottom: 20px;

  .tab-item {
    width: 120px;
    height: 40px;
    text-align: center;
    line-height: 40px;
    color: #333;
    border: 1px solid #e5e4e4;
    background-color: white;
    border-left: none;
    cursor: pointer;
    .special-item {
      .el-badge__content {
        width: 20px;
        padding: 0 5px;
      }
    }
    .item {
      .el-badge__content {
        background-color: #fd3333 !important;
        line-height: 18px;
        height: auto;
        min-width: 18px;
        min-height: 18px;
        // border-radius: 50%;
      }
      .el-badge__content.is-fixed {
        top: 14px;
        right: 2px;
      }
    }
  }
  .active {
    background-color: #ffc200;
    font-weight: bold;
  }
  .tab-item:first-child {
    border-left: 1px solid #e5e4e4;
  }
}
</style>
