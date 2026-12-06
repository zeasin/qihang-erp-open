import request from '@/utils/request'

/**
 * 统一发货记录查询接口
 * type: 0=本地仓, 300=供应商, 200=云仓
 */
export function listShipRecord(query?: Record<string, any>) {
  return request({ url: '/api/erp-api/ship/record/record_list', method: 'get', params: query })
}
