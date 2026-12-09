import request from '@/utils/request'
import { resolveOrderStatus } from '@/utils/orderStatus'

// 查询列表页接口
export const getOrderDetailPage = (params: any) => {
  return request({
    url: '/order/conditionSearch',
    method: 'get',
    params: {
      ...params,
      status: resolveOrderStatus(params.status) || undefined
    }
  })
}

// 查看接口
export const queryOrderDetailById = (params: any) => {
  return request({
    url: `/order/details/${params.orderId}`,
    method: 'get'
  })
}

export type OrderFulfillmentAction = 'food-ready' | 'delivery' | 'delivered'

export const updateOrderFulfillment = (action: OrderFulfillmentAction, orderId: number | string) => {
  return request({
    url: `/order/${action}/${orderId}`,
    method: 'put'
  })
}

//订单取消
export const orderCancel = (params: any) => {
  return request({
    url: '/order/cancel',
    method: 'put' /*  */,
    data: { ...params }
  })
}

//接单
export const orderAccept = (orderId: number | string) => {
  return request({
    url: `/order/confirm/${orderId}`,
    method: 'put'
  })
}

//拒单
export const orderReject = (params: any) => {
  return request({
    url: '/order/rejection',
    method: 'put' /*  */,
    data: { ...params }
  })
}

// 按订单状态统计数量
export const getOrderListBy = (params: any) => {
  return request({
    url: '/order/statistics',
    method: 'get' /*  */
  })
}
