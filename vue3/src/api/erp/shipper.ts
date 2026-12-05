import request from '@/utils/request'

// 发货仓分页
export function listShipper(query?: Record<string, any>) {
  return request({ url: '/api/erp-api/erp/shipper/list', method: 'get', params: query })
}

// 启用的发货仓选项
export function shipperOptions(query?: Record<string, any>) {
  return request({ url: '/api/erp-api/erp/shipper/options', method: 'get', params: query })
}

// 新增发货仓
export function addShipper(data: Record<string, any>) {
  return request({ url: '/api/erp-api/erp/shipper', method: 'post', data })
}

// 修改发货仓
export function updateShipper(data: Record<string, any>) {
  return request({ url: '/api/erp-api/erp/shipper', method: 'put', data })
}

// 删除发货仓
export function delShipper(id: number | string) {
  return request({ url: '/api/erp-api/erp/shipper/' + id, method: 'delete' })
}
