export enum OrderStatus {
  PENDING_PAYMENT = 'PENDING_PAYMENT',
  PENDING_ACCEPTANCE = 'PENDING_ACCEPTANCE',
  ACCEPTED = 'ACCEPTED',
  READY_FOR_PICKUP = 'READY_FOR_PICKUP',
  DELIVERING = 'DELIVERING',
  DELIVERED = 'DELIVERED',
  COMPLETED = 'COMPLETED',
  CANCELLED = 'CANCELLED',
}

const labels: Record<OrderStatus, string> = {
  [OrderStatus.PENDING_PAYMENT]: '待付款',
  [OrderStatus.PENDING_ACCEPTANCE]: '待接单',
  [OrderStatus.ACCEPTED]: '已接单',
  [OrderStatus.READY_FOR_PICKUP]: '已出餐，待取餐',
  [OrderStatus.DELIVERING]: '配送中',
  [OrderStatus.DELIVERED]: '已送达，待确认',
  [OrderStatus.COMPLETED]: '已完成',
  [OrderStatus.CANCELLED]: '已取消',
}

const legacyStatuses: Record<number, OrderStatus> = {
  1: OrderStatus.PENDING_PAYMENT,
  2: OrderStatus.PENDING_ACCEPTANCE,
  3: OrderStatus.ACCEPTED,
  4: OrderStatus.DELIVERING,
  5: OrderStatus.COMPLETED,
  6: OrderStatus.CANCELLED,
}

export function resolveOrderStatus(value: unknown): OrderStatus | null {
  if (typeof value === 'string' && Object.prototype.hasOwnProperty.call(labels, value)) {
    return value as OrderStatus
  }
  if (typeof value === 'number' || typeof value === 'string') {
    return legacyStatuses[Number(value)] || null
  }
  return null
}

export function getOrderStatusLabel(value: unknown): string {
  const status = resolveOrderStatus(value)
  if (status) return labels[status]
  if (value === 7 || value === '7') return '退款'
  return '未知状态'
}

export function canCancelOrder(value: unknown): boolean {
  return [
    OrderStatus.PENDING_PAYMENT,
    OrderStatus.ACCEPTED,
    OrderStatus.DELIVERING,
    OrderStatus.COMPLETED,
  ].includes(resolveOrderStatus(value))
}
