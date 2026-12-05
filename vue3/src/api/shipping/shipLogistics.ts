import request from '@/utils/request'

// 启用发货快递列表（发货/商家物流下拉数据源）
export function listShipLogistics(query?: Record<string, any>) {
  return request({ url: 'api/erp-api/ship/logistics/list', method: 'get', params: query })
}

// 发货快递分页管理（含停用，仅总部）
export function pageShipLogistics(query?: Record<string, any>) {
  return request({ url: 'api/erp-api/ship/logistics/page', method: 'get', params: query })
}

// 新增发货快递
export function addShipLogistics(data: Record<string, any>) {
  return request({ url: 'api/erp-api/ship/logistics', method: 'post', data })
}

// 修改发货快递
export function updateShipLogistics(data: Record<string, any>) {
  return request({ url: 'api/erp-api/ship/logistics', method: 'put', data })
}

// 删除发货快递
export function delShipLogistics(id: number | string) {
  return request({ url: `api/erp-api/ship/logistics/${id}`, method: 'delete' })
}

// 发货快递-面单绑定行列表（设置页平台面板数据源）
export function listLogisticsBindings(shipLogisticsId: number | string) {
  return request({ url: 'api/erp-api/ship/logistics/bindings', method: 'get', params: { shipLogisticsId } })
}

// 单平台保存绑定行
export function saveLogisticsBinding(data: Record<string, any>) {
  return request({ url: 'api/erp-api/ship/logistics/bindings/save', method: 'post', data })
}

// 平台快递行候选（按平台选择）
export function listLogisticsMappingOptions(params?: Record<string, any>) {
  return request({ url: 'api/erp-api/ship/logistics/mappingOptions', method: 'get', params })
}

// 本发货快递已开通的平台（列表「开通平台」用）
export function getLogisticsPlatforms(shipLogisticsId: number | string) {
  return request({ url: 'api/erp-api/ship/logistics/platforms', method: 'get', params: { shipLogisticsId } })
}

// 面单账号候选
export function listLogisticsAccountOptions(params?: Record<string, any>) {
  return request({ url: 'api/erp-api/ship/logistics/accountOptions', method: 'get', params })
}

// 标准打单模板候选（按平台 + 快递编码）
export function listStandardTemplates(params: Record<string, any>) {
  return request({ url: 'api/erp-api/ship/logistics/standardTemplates', method: 'get', params })
}

// ---- 旧「常用快递收藏」调用兼容：改为平台快递映射行，字段结构保持旧格式 ----
// 旧行结构：{ logisticsId=映射行id, logisticsName=名称, logisticsCode=编码, shopType=平台 }
function toLegacyRows(rows: any[]) {
  return (rows || []).map((c: any) => ({
    logisticsId: c.id,
    logisticsName: c.name,
    logisticsCode: c.code,
    shopType: c.platformId
  }))
}

export function getFavoriteList(query?: Record<string, any>) {
  return request({ url: 'api/erp-api/logistics/list_status', method: 'get', params: query }).then((res: any) => {
    const rows = toLegacyRows(res.rows)
    return { ...res, data: rows, rows }
  })
}
