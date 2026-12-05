<template>
  <div class="app-container">
    <el-form v-show="showSearch" ref="queryFormRef" :model="queryParams" size="small" :inline="true" label-width="60px">
      <el-form-item label="名称" prop="name">
        <el-input v-model="queryParams.name" placeholder="快递公司名称" clearable style="width: 180px" @keyup.enter="handleQuery" />
      </el-form-item>
      <el-form-item label="状态" prop="status">
        <el-select v-model="queryParams.status" placeholder="全部" clearable style="width: 110px">
          <el-option label="启用" :value="1" />
          <el-option label="停用" :value="0" />
        </el-select>
      </el-form-item>
      <el-form-item>
        <el-button type="primary" size="small" @click="handleQuery"><el-icon><Search /></el-icon>搜索</el-button>
        <el-button size="small" @click="resetQuery"><el-icon><Refresh /></el-icon>重置</el-button>
      </el-form-item>
    </el-form>

    <el-row :gutter="10" class="mb8">
      <el-col :span="1.5">
        <el-button type="primary" plain size="small" @click="openAddDialog"><el-icon><Plus /></el-icon>新增</el-button>
      </el-col>
      <right-toolbar v-model:showSearch="showSearch" @queryTable="getList" />
    </el-row>

    <el-table v-loading="loading" :data="list" size="small" border>
      <el-table-column label="快递公司" prop="name" min-width="150" show-overflow-tooltip />
      <el-table-column label="内部编码" prop="code" width="110" align="center" />
      <el-table-column label="开通平台" min-width="230">
        <template #default="{ row }">
          <template v-if="configuredPlatformsOf(row).length">
            <span v-for="p in configuredPlatformsOf(row)" :key="p.id" class="platform-cell">
              <el-tooltip :content="p.label + ' · ' + (p.waybillMode === 2 ? '手动发货' : '电子面单')" placement="top">
                <svg-icon :icon-class="p.icon" class-name="platform-icon" />
              </el-tooltip>
              <el-tag size="small" :type="p.waybillMode === 2 ? 'info' : 'success'">
                {{ p.waybillMode === 2 ? '手动发货' : '电子面单' }}
              </el-tag>
            </span>
          </template>
          <span v-else class="sub-text">未配置</span>
        </template>
      </el-table-column>
      <el-table-column label="状态" width="80" align="center">
        <template #default="{ row }">
          <el-tag size="small" :type="row.status === 1 ? 'success' : 'info'">{{ row.status === 1 ? '启用' : '停用' }}</el-tag>
        </template>
      </el-table-column>
      <el-table-column label="备注" prop="remark" min-width="130" show-overflow-tooltip />
      <el-table-column label="更新时间" width="150" align="center">
        <template #default="{ row }">{{ row.updateTime ? parseTime(row.updateTime, '{y}-{m}-{d} {h}:{i}') : '-' }}</template>
      </el-table-column>
      <el-table-column label="操作" width="170" align="center" fixed="right">
        <template #default="{ row }">
          <el-button size="small" type="primary" link @click="openSetting(row)">设置</el-button>
          <el-button size="small" type="primary" link @click="openEditDialog(row)">修改</el-button>
          <el-button size="small" type="danger" link @click="handleDelete(row)">删除</el-button>
        </template>
      </el-table-column>
    </el-table>

    <pagination v-show="total > 0" v-model:page="queryParams.pageNum" v-model:limit="queryParams.pageSize" :total="total" @pagination="getList" />

    <!-- 新增/修改发货快递：仅名称/编码 -->
    <el-dialog v-model="addOpen" :title="addForm.id ? '修改发货快递' : '新增发货快递'" width="520px" append-to-body :close-on-click-modal="false">
      <el-form ref="addFormRef" :model="addForm" :rules="addRules" label-width="100px" size="small">
        <el-form-item label="名称" prop="name">
          <el-input v-model="addForm.name" maxlength="64" placeholder="如：中通快递" />
        </el-form-item>
        <el-form-item label="内部编码">
          <el-input v-model="addForm.code" maxlength="32" placeholder="如：ZTO（可空）" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button size="small" @click="addOpen = false">取 消</el-button>
        <el-button size="small" type="primary" :loading="addSubmitting" @click="submitAddForm">{{ addForm.id ? '保 存' : '保存并配置' }}</el-button>
      </template>
    </el-dialog>

    <!-- 打单基础设置：左侧固定全部平台，右侧平台发货配置 -->
    <el-drawer
      v-model="settingOpen"
      :title="'打单基础设置 - ' + (settingLogistics ? settingLogistics.name : '')"
      size="62%"
      append-to-body
      class="ship-logistics-drawer"
    >
      <div class="drawer-body">
        <!-- 左侧：系统支持平台（固定全列） -->
        <div class="platform-list">
          <div
            v-for="p in allPlatforms"
            :key="p.id"
            class="platform-item"
            :class="{ active: activePlatform === p.id }"
            @click="switchPlatform(p.id)"
          >
            <span class="platform-name">
              <svg-icon :icon-class="p.icon" class-name="platform-logo" />
              {{ p.label }}
            </span>
            <el-tag v-if="isConfigured(p.id)" size="small" type="success" class="platform-badge">已配置</el-tag>
          </div>
        </div>
        <!-- 右侧：当前平台发货配置 -->
        <div class="platform-panel">
          <template v-if="activeConfig">
            <div class="panel-toolbar">
              <span class="panel-title">{{ activePlatformName }} · 发货配置</span>
            </div>
            <el-form label-width="110px" size="small" class="config-form">
              <el-form-item label="发货方式">
                <el-radio-group v-model="activeConfig.waybillMode">
                  <el-radio :label="1">电子面单</el-radio>
                  <el-radio :label="2">手动发货</el-radio>
                </el-radio-group>
              </el-form-item>
              <el-form-item label="平台快递" required>
                <el-select v-model="activeConfig.logisticsCompanyId" clearable filterable placeholder="必选：选择该平台的快递公司" style="width: 100%" @change="onConfigCompanyChange">
                  <el-option v-for="m in platformCompanyOptions" :key="m.id" :label="mappingLabel(m)" :value="Number(m.id)" />
                </el-select>
              </el-form-item>
              <template v-if="activeConfig.waybillMode === 1">
                <el-form-item label="面单账号" required>
                  <el-select v-model="activeConfig.accountId" clearable filterable placeholder="选择该平台的电子面单账号" style="width: 100%" @change="onConfigAccountChange">
                    <el-option v-for="a in activeAccountOptions" :key="a.id" :label="accountLabel(a)" :value="a.id" />
                  </el-select>
                </el-form-item>
                <el-form-item label="寄件信息源">
                  <el-radio-group v-model="activeConfig.senderType">
                    <el-radio :label="2">发货仓寄件信息</el-radio>
                    <el-radio :label="1">固定寄件信息</el-radio>
                  </el-radio-group>
                </el-form-item>
                <el-form-item label="联系人">
                  <el-input v-model="activeConfig.senderContact" maxlength="32" style="width: 220px" />
                </el-form-item>
                <el-form-item label="手机号">
                  <el-input v-model="activeConfig.senderPhone" maxlength="20" style="width: 220px" />
                </el-form-item>
                <template v-if="activeConfig.senderType === 1">
                  <el-form-item label="省市区">
                    <el-cascader v-model="activeConfig.senderRegion" style="width: 100%" :options="pcaTextArr" @change="onConfigRegionChange" />
                  </el-form-item>
                  <el-form-item label="详细地址">
                    <el-input v-model="activeConfig.senderAddress" maxlength="255" />
                  </el-form-item>
                </template>
                <el-alert v-else type="info" :closable="false" show-icon style="margin-bottom: 12px">
                  <template #title>发货仓寄件信息：取号寄件人取订单发货仓</template>
                </el-alert>
                <el-form-item label="打单模板" required>
                  <el-select
                    v-model="activeConfig.templateId"
                    clearable
                    filterable
                    :disabled="!canSelectTemplate"
                    :placeholder="canSelectTemplate ? '必选：选择该快递在该平台的标准模板' : '请先选择快递公司与电子面单账号'"
                    style="width: 100%"
                  >
                    <el-option
                      v-for="t in standardTemplates"
                      :key="t.templateId"
                      :label="t.templateName || ('模板#' + t.templateId)"
                      :value="t.templateId"
                    />
                  </el-select>
                </el-form-item>
                <el-form-item label="启用面单">
                  <el-switch v-model="activeConfig.status" :active-value="1" :inactive-value="0" />
                </el-form-item>
              </template>
              <el-alert v-else type="info" :closable="false" show-icon>
                <template #title>手动发货无需电子面单账号：发货时通过「手动设置单号」录入快递单号。</template>
              </el-alert>
            </el-form>
            <div class="panel-footer">
              <el-button size="small" type="primary" :loading="saving" @click="savePlatform">保存本平台</el-button>
              <el-button size="small" @click="settingOpen = false">关 闭</el-button>
            </div>
          </template>
        </div>
      </div>
    </el-drawer>
  </div>
</template>

<script setup lang="ts">
import { ref, reactive, computed, onMounted } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { Search, Refresh, Plus } from '@element-plus/icons-vue'
import type { FormInstance } from 'element-plus'
import SvgIcon from '@/components/SvgIcon/index.vue'
import Pagination from '@/components/Pagination/index.vue'
import RightToolbar from '@/components/RightToolbar/index.vue'
import { parseTime } from '@/utils/zhijian'
import { pcaTextArr } from '@/utils/chinaAreaData'
import { getWaybillAccountList } from '@/api/shop/ewaybill'
import {
  pageShipLogistics,
  addShipLogistics,
  updateShipLogistics,
  delShipLogistics,
  listLogisticsBindings,
  saveLogisticsBinding,
  listLogisticsMappingOptions,
  getLogisticsPlatforms,
  listStandardTemplates
} from '@/api/shipping/shipLogistics'

defineOptions({ name: 'ShipLogistics' })

// 系统支持的平台（设置页左侧固定全列，EnumShopType）
const ALL_PLATFORMS = [
  { id: 100, label: '淘宝', icon: 'tao' },
  { id: 200, label: '京东', icon: 'jd' },
  { id: 300, label: '拼多多', icon: 'pdd' },
  { id: 400, label: '抖店', icon: 'dou' },
  { id: 500, label: '微信小店', icon: 'wei' },
  { id: 600, label: '快手', icon: 'kuai' },
  { id: 700, label: '小红书', icon: 'xhs' }
]

function defaultConfig(): Record<string, any> {
  return {
    id: null,
    waybillMode: 1,
    accountId: null,
    accountType: null,
    accountName: null,
    shopId: null,
    branchName: null,
    logisticsCompanyId: null,
    senderType: 2,
    senderContact: null,
    senderPhone: null,
    senderProvince: null,
    senderCity: null,
    senderDistrict: null,
    senderRegion: [],
    senderAddress: null,
    templateType: 1,
    templateId: null,
    status: 1
  }
}

const loading = ref(false)
const showSearch = ref(true)
const total = ref(0)
const list = ref<any[]>([])
const queryFormRef = ref<FormInstance>()
// 快递id → 已开通平台ID列表（列表「开通平台」列）
const platformsByRow = ref<Record<number, any[]>>({})

const queryParams = reactive<any>({ pageNum: 1, pageSize: 20, name: null, status: null })

// ===== 新增/修改弹窗 =====
const addOpen = ref(false)
const addSubmitting = ref(false)
const addFormRef = ref<FormInstance>()
const addForm = reactive<any>({ id: null, name: null, code: null })
const addRules = {
  name: [{ required: true, message: '名称不能为空', trigger: 'blur' }]
}

// ===== 打单基础设置抽屉 =====
const settingOpen = ref(false)
const settingLogistics = ref<any>(null)
const allPlatforms = ALL_PLATFORMS
const activePlatform = ref<number | null>(null)
// 平台ID → 平台发货配置
const configs = ref<Record<number, any>>({})
const saving = ref(false)
const standardTemplates = ref<any[]>([])
const accountList = ref<any[]>([])
// 平台快递候选（按平台懒加载）
const ptOptionMap = reactive<Record<number, any[]>>({})

const activePlatformName = computed(() => {
  const p = allPlatforms.find(x => x.id === activePlatform.value)
  return p ? p.label : ''
})
const activeConfig = computed(() => {
  return activePlatform.value == null ? null : (configs.value[activePlatform.value] || null)
})
/** 当前平台所选快递公司 */
const currentCourierCompany = computed(() => {
  const c = activeConfig.value
  if (!c || !c.logisticsCompanyId) return null
  return (ptOptionMap[activePlatform.value as number] || []).find(m => Number(m.id) === Number(c.logisticsCompanyId)) || null
})
/** 当前平台的面单账号候选 */
const activeAccountOptions = computed(() => {
  return accountList.value.filter(a => a.shopType === activePlatform.value)
})
/** 当前平台的快递公司候选 */
const platformCompanyOptions = computed(() => {
  if (!settingLogistics.value) return []
  return ptOptionMap[activePlatform.value as number] || []
})
/** 未选快递公司/电子面单账号前，标准模板为空不可选 */
const canSelectTemplate = computed(() => {
  const c = activeConfig.value
  return !!(c && (c.waybillMode || 1) === 1 && c.accountId && currentCourierCompany.value && currentCourierCompany.value.code)
})

function accountLabel(a: any) {
  const address = [a.province, a.city, a.district, a.detail || a.addressAddress]
    .filter(x => x && String(x).trim())
    .join('')
  const parts = [a.name || ('账号#' + a.id)]
  if (a.branchCode) parts.push('网点编码:' + a.branchCode)
  if (address) parts.push(address)
  if (a.settleAccount) parts.push('月结:' + a.settleAccount)
  return parts.join(' · ')
}

function mappingLabel(m: any) {
  return (m.name || '') + (m.code ? '（' + m.code + '）' : '') + (m.logisticsId ? ' · ID:' + m.logisticsId : '')
}

function getList() {
  loading.value = true
  pageShipLogistics(queryParams).then((res: any) => {
    list.value = res.rows || []
    total.value = res.total || 0
    loadRowPlatforms()
  }).finally(() => { loading.value = false })
}

function handleQuery() {
  queryParams.pageNum = 1
  getList()
}

function resetQuery() {
  queryFormRef.value?.resetFields()
  handleQuery()
}

/** 列表「开通平台」列：逐行加载已绑定的面单平台 */
function loadRowPlatforms() {
  const map: Record<number, any[]> = {}
  const tasks = list.value.map(c => getLogisticsPlatforms(c.id)
    .then((r: any) => { map[c.id] = r.code === 200 ? (r.data || []) : [] })
    .catch(() => { map[c.id] = [] }))
  Promise.all(tasks).then(() => { platformsByRow.value = map })
}

/** 列表「开通平台」：已配置的平台 + 发货方式 */
function configuredPlatformsOf(row: any) {
  const rows = platformsByRow.value[row.id] || []
  return rows.map(r => {
    const platform = allPlatforms.find(x => x.id === r.shopType)
    return platform ? { ...platform, waybillMode: r.waybillMode || 1 } : null
  }).filter(Boolean) as any[]
}

// ===== 新增/修改（仅名称/编码） =====
function openAddDialog() {
  Object.assign(addForm, { id: null, name: null, code: null })
  addOpen.value = true
  addFormRef.value?.clearValidate()
}

function openEditDialog(row: any) {
  Object.assign(addForm, { id: row.id, name: row.name, code: row.code })
  addOpen.value = true
  addFormRef.value?.clearValidate()
}

function submitAddForm() {
  addFormRef.value?.validate((valid: boolean) => {
    if (!valid) return
    const data = {
      id: addForm.id || null,
      name: addForm.name,
      code: addForm.code
    }
    const isNew = !data.id
    addSubmitting.value = true
    const action = isNew ? addShipLogistics(data) : updateShipLogistics(data)
    action.then((res: any) => {
      addSubmitting.value = false
      if (res.code === 200) {
        addOpen.value = false
        ElMessage.success(isNew ? '新增成功' : '修改成功')
        getList()
        if (isNew && res.data) {
          openSetting({ id: res.data, name: data.name, code: data.code })
        }
      } else {
        ElMessage.error(res.msg || '保存失败')
      }
    }).catch(() => { addSubmitting.value = false })
  })
}

function handleDelete(row: any) {
  ElMessageBox.confirm('确认删除「' + row.name + '」？已配置的发货方式与订单将受影响。', '提示', { type: 'warning' }).then(() => {
    delShipLogistics(row.id).then((res: any) => {
      if (res.code === 200) {
        ElMessage.success('删除成功')
        getList()
      } else {
        ElMessage.error(res.msg || '删除失败')
      }
    })
  }).catch(() => {})
}

// ===== 打单基础设置（右侧抽屉） =====
function openSetting(row: any) {
  settingLogistics.value = row
  activePlatform.value = ALL_PLATFORMS[0].id
  configs.value = {}
  settingOpen.value = true
  standardTemplates.value = []
  loadBindings(row.id)
}

/** 平台快递行候选（按平台懒加载） */
function loadPtOptions(platformId: number) {
  if (!platformId) return Promise.resolve()
  if (ptOptionMap[platformId]) return Promise.resolve()
  return listLogisticsMappingOptions({ platformId }).then((res: any) => {
    ptOptionMap[platformId] = res.code === 200 ? (res.data || []) : []
  }).catch(() => { ptOptionMap[platformId] = [] })
}

/** 绑定行 → 平台配置（一平台一行） */
function loadBindings(shipLogisticsId: number) {
  listLogisticsBindings(shipLogisticsId).then((res: any) => {
    const rows = res.code === 200 ? (res.data || []) : []
    const map: Record<number, any> = {}
    rows.forEach((r: any) => {
      if (r.shopType == null) return
      map[r.shopType] = {
        ...defaultConfig(),
        id: r.id,
        waybillMode: r.waybillMode || 1,
        accountId: r.accountId,
        accountType: r.accountType,
        accountName: r.accountName,
        shopId: r.shopId,
        branchName: r.branchName,
        logisticsCompanyId: r.logisticsCompanyId != null ? Number(r.logisticsCompanyId) : null,
        senderType: r.senderType || 2,
        senderContact: r.senderContact,
        senderPhone: r.senderPhone,
        senderProvince: r.senderProvince,
        senderCity: r.senderCity,
        senderDistrict: r.senderDistrict,
        senderRegion: r.senderProvince ? [r.senderProvince, r.senderCity, r.senderDistrict] : [],
        senderAddress: r.senderAddress,
        templateType: r.templateType || 1,
        templateId: r.templateId,
        status: r.status == null ? 1 : r.status
      }
    })
    configs.value = map
    switchPlatform(activePlatform.value as number)
  })
}

function isConfigured(platformId: number) {
  const c = configs.value[platformId]
  return !!(c && (c.id || c.accountId))
}

function switchPlatform(platformId: number) {
  activePlatform.value = platformId
  if (!configs.value[platformId]) {
    configs.value[platformId] = defaultConfig()
  }
  loadPtOptions(platformId).then(() => loadTemplates(platformId))
}

/** 标准模板列表：按平台 + 当前快递编码过滤；未选快递/电子面单时为空 */
function loadTemplates(platformId: number) {
  const c = configs.value[platformId]
  const company = (currentCourierCompany.value && platformId === activePlatform.value) ? currentCourierCompany.value : null
  if (!c || (c.waybillMode || 1) !== 1 || !c.accountId || !company || !company.code) {
    standardTemplates.value = []
    return
  }
  listStandardTemplates({ platformId, cpCode: company.code }).then((res: any) => {
    standardTemplates.value = res.code === 200 ? (res.data || []).filter((t: any) => t.templateId != null) : []
  }).catch(() => { standardTemplates.value = [] })
}

function onConfigAccountChange(accountId: number) {
  const config = activeConfig.value
  if (!config) return
  const account = accountList.value.find(a => a.id === accountId)
  if (account) {
    config.accountType = account.type
    config.shopId = account.shopId
    config.accountName = account.name
    config.branchName = account.branchName
  } else {
    config.accountType = null
    config.shopId = null
    config.accountName = null
    config.branchName = null
  }
  config.templateId = null
  loadTemplates(activePlatform.value as number)
}

/** 平台快递变化：模板随之重新过滤 */
function onConfigCompanyChange() {
  if (activeConfig.value) activeConfig.value.templateId = null
  loadTemplates(activePlatform.value as number)
}

function onConfigRegionChange(val: any) {
  const config = activeConfig.value
  if (!config) return
  config.senderProvince = val && val.length > 0 ? val[0] : null
  config.senderCity = val && val.length > 1 ? val[1] : null
  config.senderDistrict = val && val.length > 2 ? val[2] : null
}

/** 保存本平台绑定行 */
function savePlatform() {
  const craft = settingLogistics.value
  const platform = allPlatforms.find(x => x.id === activePlatform.value)
  const c = activeConfig.value
  if (!craft || !platform || !c) return
  if (!c.logisticsCompanyId) {
    ElMessage.error('请选择该平台的平台快递')
    return
  }
  const mode = c.waybillMode || 1
  if (mode === 1) {
    if (!c.accountId) {
      ElMessage.error(platform.label + '：电子面单请选择面单账号')
      return
    }
    if (c.senderType === 1 && (!c.senderContact || !c.senderPhone || !c.senderProvince || !c.senderAddress)) {
      ElMessage.error(platform.label + '：固定寄件信息请补全联系人/手机/省市区/详细地址')
      return
    }
    if (!c.templateId) {
      ElMessage.error(platform.label + '：请选择打单标准模板')
      return
    }
  }
  saving.value = true
  const rowPayload = {
    id: c.id || null,
    accountId: mode === 1 ? c.accountId : null,
    shopType: platform.id,
    waybillMode: mode,
    logisticsCompanyId: c.logisticsCompanyId,
    senderType: c.senderType || 2,
    senderContact: c.senderContact || null,
    senderPhone: c.senderPhone || null,
    senderProvince: c.senderProvince || null,
    senderCity: c.senderCity || null,
    senderDistrict: c.senderDistrict || null,
    senderAddress: c.senderAddress || null,
    templateType: 1,
    templateId: c.templateId || null,
    status: c.status == null ? 1 : c.status
  }
  saveLogisticsBinding({ shipLogisticsId: craft.id, row: rowPayload }).then((res: any) => {
    saving.value = false
    if (res.code === 200) {
      ElMessage.success('保存成功')
      loadBindings(craft.id)
      getList()
    } else {
      ElMessage.error(res.msg || '保存失败')
    }
  }).catch(() => { saving.value = false })
}

onMounted(() => {
  getList()
  getWaybillAccountList({ pageNum: 1, pageSize: 500 }).then((res: any) => {
    accountList.value = res.rows || res.data || []
  })
})
</script>

<style scoped>
.sub-text { color: #909399; font-size: 12px; }
.platform-icon { width: 20px; height: 20px; margin-right: 6px; vertical-align: middle; }
.platform-cell { display: inline-flex; align-items: center; margin-right: 12px; }
.platform-logo { width: 16px; height: 16px; margin-right: 6px; vertical-align: -3px; }
.drawer-body { display: flex; height: 100%; }
.platform-list { width: 200px; border-right: 1px solid #e4e7ed; flex-shrink: 0; overflow-y: auto; background: #f8f9fb; }
.platform-item { display: flex; justify-content: space-between; align-items: center; padding: 12px 16px; cursor: pointer; border-bottom: 1px solid #f0f2f5; }
.platform-item:hover { background: #f5f7fa; }
.platform-item.active { background: #ecf5ff; color: #409eff; font-weight: bold; }
.platform-badge { flex-shrink: 0; }
.platform-panel { flex: 1; min-width: 0; display: flex; flex-direction: column; overflow: hidden; }
.panel-title { font-weight: bold; }
.panel-toolbar { padding: 12px 16px; border-bottom: 1px solid #e4e7ed; }
.config-form { flex: 1; min-height: 0; overflow-y: auto; padding: 16px; }
.panel-footer { padding: 10px 16px; border-top: 1px solid #e4e7ed; text-align: right; }
</style>

<style>
/* 抽屉挂载在 body，需非 scoped 样式 */
.ship-logistics-drawer .el-drawer__body { padding: 0; overflow: hidden; display: flex; flex-direction: column; }
</style>
