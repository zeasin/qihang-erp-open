<template>
  <div class="app-container">
    <el-form v-show="showSearch" ref="queryFormRef" :model="queryParams" size="small" :inline="true" label-width="60px">
      <el-form-item label="名称" prop="name">
        <el-input v-model="queryParams.name" placeholder="发货仓名称" clearable style="width: 180px" @keyup.enter="handleQuery" />
      </el-form-item>
      <el-form-item label="类型" prop="type">
        <el-select v-model="queryParams.type" placeholder="全部" clearable style="width: 140px">
          <el-option v-for="t in typeOptions" :key="t.value" :label="t.label" :value="t.value" />
        </el-select>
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
        <el-button type="primary" plain size="small" @click="handleAdd"><el-icon><Plus /></el-icon>新增</el-button>
      </el-col>
      <right-toolbar v-model:showSearch="showSearch" @queryTable="getList" />
    </el-row>

    <el-table v-loading="loading" :data="list" size="small" border>
      <el-table-column label="名称" prop="name" min-width="150" show-overflow-tooltip />
      <el-table-column label="类型" width="110" align="center">
        <template #default="{ row }">{{ typeLabel(row.type) }}</template>
      </el-table-column>
      <el-table-column label="联系人" prop="contact" width="100" show-overflow-tooltip />
      <el-table-column label="手机号" prop="phone" width="120" show-overflow-tooltip />
      <el-table-column label="发货地址" min-width="170" show-overflow-tooltip>
        <template #default="{ row }">{{ shipperAddress(row) }}</template>
      </el-table-column>
      <el-table-column label="状态" width="70" align="center">
        <template #default="{ row }">
          <el-tag size="small" :type="row.status === 1 ? 'success' : 'info'">
            {{ row.status === 1 ? '启用' : '停用' }}
          </el-tag>
        </template>
      </el-table-column>
      <el-table-column label="备注" prop="remark" min-width="120" show-overflow-tooltip />
      <el-table-column label="操作" width="140" align="center" fixed="right">
        <template #default="{ row }">
          <el-button size="small" type="primary" link @click="handleEdit(row)">修改</el-button>
          <el-button size="small" type="danger" link @click="handleDelete(row)">删除</el-button>
        </template>
      </el-table-column>
    </el-table>

    <pagination v-show="total > 0" v-model:page="queryParams.pageNum" v-model:limit="queryParams.pageSize" :total="total" @pagination="getList" />

    <el-dialog v-model="open" :title="form.id ? '修改发货仓' : '新增发货仓'" width="560px" append-to-body :close-on-click-modal="false">
      <el-form ref="formRef" :model="form" :rules="rules" label-width="100px" size="small">
        <el-form-item label="名称" prop="name">
          <el-input v-model="form.name" maxlength="64" placeholder="请输入发货仓名称" />
        </el-form-item>
        <el-form-item label="类型" prop="type">
          <el-select v-model="form.type" placeholder="请选择" style="width: 100%" :disabled="!!form.id" @change="onTypeChange">
            <el-option v-for="t in typeOptions" :key="t.value" :label="t.label" :value="t.value" />
          </el-select>
        </el-form-item>
        <el-form-item label="发货主体" prop="subjectId">
          <el-select v-model="form.subjectId" filterable placeholder="请选择" style="width: 100%" :disabled="!!form.id" @change="onSubjectChange">
            <el-option v-for="s in subjectOptions" :key="s.id" :label="s.name" :value="s.id" />
          </el-select>
        </el-form-item>
        <el-form-item label="联系人" prop="contact">
          <el-input v-model="form.contact" maxlength="32" />
        </el-form-item>
        <el-form-item label="手机号" prop="phone">
          <el-input v-model="form.phone" maxlength="20" placeholder="请输入手机号" />
        </el-form-item>
        <el-form-item label="省市区" prop="province">
          <el-cascader v-model="provinces" style="width: 100%" :options="pcaTextArr" @change="onProvinceChange" />
        </el-form-item>
        <el-form-item label="详细地址" prop="address">
          <el-input v-model="form.address" maxlength="255" placeholder="请输入详细地址" />
        </el-form-item>
        <el-form-item label="状态">
          <el-radio-group v-model="form.status">
            <el-radio :label="1">启用</el-radio>
            <el-radio :label="0">停用</el-radio>
          </el-radio-group>
        </el-form-item>
        <el-form-item label="备注">
          <el-input v-model="form.remark" type="textarea" :rows="2" maxlength="255" />
        </el-form-item>
      </el-form>
      <el-alert type="info" :closable="false" show-icon>
        <template #title>发货仓为纯地址档案；快递、面单账号、打单模板在「发货快递设置」页维护。</template>
      </el-alert>
      <template #footer>
        <el-button size="small" @click="open = false">取 消</el-button>
        <el-button size="small" type="primary" :loading="submitting" @click="submitForm">确 定</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup lang="ts">
import { ref, reactive, computed, onMounted } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { Search, Refresh, Plus } from '@element-plus/icons-vue'
import type { FormInstance } from 'element-plus'
import Pagination from '@/components/Pagination/index.vue'
import RightToolbar from '@/components/RightToolbar/index.vue'
import { pcaTextArr } from '@/utils/chinaAreaData'
import { listShipper, addShipper, updateShipper, delShipper } from '@/api/erp/shipper'
import { listWarehouse } from '@/api/wms/warehouse'
import { listAllSupplier } from '@/api/goods/supplier'

defineOptions({ name: 'ErpShipper' })

const TYPE_OPTIONS = [
  { value: 0, label: '本地仓' },
  { value: 100, label: '京东云仓' },
  { value: 110, label: '吉客云云仓' },
  { value: 200, label: '系统云仓' },
  { value: 300, label: '供应商' }
]

const loading = ref(false)
const submitting = ref(false)
const showSearch = ref(true)
const total = ref(0)
const list = ref<any[]>([])
const typeOptions = TYPE_OPTIONS
const warehouseList = ref<any[]>([])
const supplierList = ref<any[]>([])
const provinces = ref<any[]>([])
const open = ref(false)

const queryFormRef = ref<FormInstance>()
const formRef = ref<FormInstance>()
const queryParams = reactive<any>({ pageNum: 1, pageSize: 10, name: null, type: null, status: null })
const form = reactive<any>({ type: 0, status: 1, subjectId: null })

const rules = {
  name: [{ required: true, message: '名称不能为空', trigger: 'blur' }],
  contact: [{ required: true, message: '联系人不能为空', trigger: 'blur' }],
  phone: [{ required: true, message: '手机号不能为空', trigger: 'blur' }],
  province: [{ required: true, message: '请选择省市区', trigger: 'change' }],
  address: [{ required: true, message: '详细地址不能为空', trigger: 'blur' }],
  type: [{ required: true, message: '请选择类型', trigger: 'change' }],
  subjectId: [{ required: true, message: '请选择发货主体', trigger: 'change' }]
}

/** 发货仓类型 → 仓库类型 */
const WAREHOUSE_TYPE_MAP: Record<number, string> = { 0: 'LOCAL', 100: 'JDYC', 110: 'JKYYC', 200: 'CLOUD' }

/** 发货主体候选：供应商类型取供应商，其余按仓库类型过滤 */
const subjectOptions = computed(() => {
  if (form.type === 300) {
    return supplierList.value.map(s => ({ id: s.id, name: s.name + (s.number ? '（' + s.number + '）' : '') }))
  }
  const expected = WAREHOUSE_TYPE_MAP[form.type]
  return warehouseList.value
    .filter(w => !expected || w.warehouseType === expected)
    .map(w => ({ id: w.id, name: w.warehouseName }))
})

function typeLabel(type: number) {
  const t = TYPE_OPTIONS.find(x => x.value === type)
  return t ? t.label : '-'
}

function getList() {
  loading.value = true
  listShipper(queryParams).then((res: any) => {
    list.value = res.rows || []
    total.value = res.total || 0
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

function handleAdd() {
  Object.assign(form, { id: null, type: 0, status: 1, subjectId: null, name: null, contact: null, phone: null, province: null, city: null, district: null, address: null, remark: null })
  provinces.value = []
  open.value = true
  formRef.value?.clearValidate()
}

function handleEdit(row: any) {
  Object.assign(form, row)
  provinces.value = row.province ? [row.province, row.city, row.district] : []
  open.value = true
  formRef.value?.clearValidate()
}

function onProvinceChange(val: any) {
  form.province = val && val.length > 0 ? val[0] : null
  form.city = val && val.length > 1 ? val[1] : null
  form.district = val && val.length > 2 ? val[2] : null
}

function shipperAddress(row: any) {
  const parts = [row.province, row.city, row.district, row.address].filter(x => x)
  return parts.length > 0 ? parts.join('') : '-'
}

function onTypeChange() {
  form.subjectId = null
}

/** 选发货主体后自动带出联系人/地址（供应商取 linkMan/contact/county；仓库取 contacts/phone/county） */
function onSubjectChange(subjectId: number) {
  if (!subjectId) return
  if (form.type === 300) {
    const s = supplierList.value.find(x => String(x.id) === String(subjectId))
    if (s) {
      form.contact = s.linkMan || null
      form.phone = s.contact || null
      form.province = s.province || null
      form.city = s.city || null
      form.district = s.county || null
      form.address = s.address || null
    }
  } else {
    const s = warehouseList.value.find(x => String(x.id) === String(subjectId))
    if (s) {
      form.contact = s.contacts || null
      form.phone = s.phone || null
      form.province = s.province || null
      form.city = s.city || null
      form.district = s.county || null
      form.address = s.address || null
    }
  }
  provinces.value = form.province ? [form.province, form.city, form.district] : []
}

function submitForm() {
  formRef.value?.validate((valid: boolean) => {
    if (!valid) return
    submitting.value = true
    const action = form.id ? updateShipper(form) : addShipper(form)
    action.then((res: any) => {
      submitting.value = false
      if (res.code === 200) {
        ElMessage.success(form.id ? '修改成功' : '新增成功')
        open.value = false
        getList()
      } else {
        ElMessage.error(res.msg || '保存失败')
      }
    }).catch(() => { submitting.value = false })
  })
}

function handleDelete(row: any) {
  ElMessageBox.confirm('确认删除发货仓「' + row.name + '」？', '提示', { type: 'warning' }).then(() => {
    delShipper(row.id).then((res: any) => {
      if (res.code === 200) {
        ElMessage.success('删除成功')
        getList()
      } else {
        ElMessage.error(res.msg || '删除失败')
      }
    })
  }).catch(() => {})
}

onMounted(() => {
  getList()
  listWarehouse({ pageNum: 1, pageSize: 1000 }).then((res: any) => {
    warehouseList.value = res.rows || res.data || []
  })
  listAllSupplier({ pageNum: 1, pageSize: 1000 }).then((res: any) => {
    supplierList.value = res.rows || res.data || []
  })
})
</script>
