<template>
  <div class="app-container">
    <el-form v-show="showSearch" ref="queryFormRef" :model="queryParams" size="small" :inline="true" label-width="86px">
      <el-form-item label="商户名称" prop="name">
        <el-input v-model="queryParams.name" placeholder="请输入商户名称" clearable @keyup.enter="handleQuery" />
      </el-form-item>
      <el-form-item label="商户编码" prop="number">
        <el-input v-model="queryParams.number" placeholder="请输入商户编码" clearable @keyup.enter="handleQuery" />
      </el-form-item>
      <el-form-item label="联系人" prop="linkMan">
        <el-input v-model="queryParams.linkMan" placeholder="请输入联系人" clearable @keyup.enter="handleQuery" />
      </el-form-item>
      <el-form-item>
        <el-button type="primary" size="small" @click="handleQuery"><el-icon><Search /></el-icon>搜索</el-button>
        <el-button size="small" @click="resetQuery"><el-icon><Refresh /></el-icon>重置</el-button>
      </el-form-item>
    </el-form>

    <el-row :gutter="10" class="mb8">
      <el-col :span="1.5">
        <el-button type="primary" plain size="small" @click="handleAdd"><el-icon><Plus /></el-icon>新增商户</el-button>
      </el-col>
      <RightToolbar :showSearch="showSearch" @queryTable="getList" />
    </el-row>

    <el-table v-loading="loading" :data="merchantList">
      <el-table-column label="ID" align="center" prop="id" width="60" />
      <el-table-column label="商户名称" align="left" prop="name" min-width="150" />
      <el-table-column label="商户编码" align="center" prop="number" width="120" />
      <el-table-column label="社会信用代码" align="center" prop="usci" width="150" />
      <el-table-column label="法人" align="center" prop="faren" width="100" />
      <el-table-column label="联系人" align="center" prop="linkMan" width="100" />
      <el-table-column label="手机号" align="center" prop="mobile" width="120" />
      <el-table-column label="联系地址" align="left" prop="address" min-width="200" show-overflow-tooltip />
      <el-table-column label="备注" align="center" prop="remark" width="150" show-overflow-tooltip />
      <el-table-column label="状态" align="center" prop="status" width="80">
        <template #default="scope">
          <el-tag v-if="String(scope.row.status) === '0'" type="success" size="small">启用</el-tag>
          <el-tag v-else-if="String(scope.row.status) === '1'" type="danger" size="small">禁用</el-tag>
          <el-tag v-else type="info" size="small">未知</el-tag>
        </template>
      </el-table-column>
      <el-table-column label="操作" align="center" width="240">
        <template #default="scope">
          <el-button size="small" type="text" @click="handleUpdate(scope.row)">修改</el-button>
          <el-button size="small" type="text" @click="handleDelete(scope.row)">删除</el-button>
          <el-button size="small" type="text" @click="handleSetLogin(scope.row)">设置登录账号</el-button>
        </template>
      </el-table-column>
    </el-table>

    <pagination v-show="total > 0" :total="total" v-model:page="queryParams.pageNum" v-model:limit="queryParams.pageSize" @pagination="getList" />

    <el-dialog :title="title" v-model="open" width="600px" append-to-body>
      <el-form ref="formRef" :model="form" :rules="rules" label-width="120px">
        <el-form-item label="商户名称" prop="name">
          <el-input v-model="form.name" placeholder="请输入商户名称" />
        </el-form-item>
        <el-form-item label="商户编码" prop="number">
          <el-input v-model="form.number" placeholder="请输入商户编码" />
        </el-form-item>
        <el-form-item label="社会信用代码" prop="usci">
          <el-input v-model="form.usci" placeholder="请输入社会信用代码" />
        </el-form-item>
        <el-form-item label="法人" prop="faren">
          <el-input v-model="form.faren" placeholder="请输入法人" />
        </el-form-item>
        <el-form-item label="联系人" prop="linkMan">
          <el-input v-model="form.linkMan" placeholder="请输入联系人" />
        </el-form-item>
        <el-form-item label="手机号" prop="mobile">
          <el-input v-model="form.mobile" placeholder="请输入手机号" />
        </el-form-item>
        <el-form-item label="联系地址" prop="address">
          <el-input v-model="form.address" placeholder="请输入联系地址" />
        </el-form-item>
        <template v-if="!form.id">
          <el-form-item label="登录账号" prop="loginName">
            <el-input v-model="form.loginName" placeholder="请输入登录账号" />
          </el-form-item>
          <el-form-item label="登录密码" prop="loginPwd">
            <el-input v-model="form.loginPwd" type="password" placeholder="请输入登录密码" show-password />
          </el-form-item>
        </template>
        <el-form-item label="备注" prop="remark">
          <el-input v-model="form.remark" type="textarea" placeholder="备注" />
        </el-form-item>
        <el-form-item v-if="form.id" label="状态" prop="status">
          <el-radio-group v-model="form.status">
            <el-radio value="0">启用</el-radio>
            <el-radio value="1">禁用</el-radio>
          </el-radio-group>
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button type="primary" @click="submitForm">确 定</el-button>
        <el-button @click="cancel">取 消</el-button>
      </template>
    </el-dialog>

    <el-dialog title="设置登录账号" v-model="loginOpen" width="500px" append-to-body>
      <el-form ref="loginFormRef" :model="loginForm" :rules="loginRules" label-width="100px">
        <el-form-item label="商户名称">
          <span>{{ loginForm.name }}</span>
        </el-form-item>
        <el-form-item label="登录账号" prop="loginName">
          <el-input v-model="loginForm.loginName" placeholder="请输入登录账号" />
        </el-form-item>
        <el-form-item label="登录密码" prop="loginPwd">
          <el-input v-model="loginForm.loginPwd" type="password" placeholder="留空则不修改密码" show-password />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button type="primary" @click="submitLogin">确 定</el-button>
        <el-button @click="loginOpen = false">取 消</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup lang="ts">
import { ref, reactive, onMounted } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import type { FormInstance, FormRules } from 'element-plus'
import { Search, Refresh, Plus } from '@element-plus/icons-vue'
import { pageListMerchant, getMerchant, addMerchant, updateMerchant, setMerchantLoginName, delMerchant } from '@/api/shop/merchant'
import Pagination from '@/components/Pagination/index.vue'
import RightToolbar from '@/components/RightToolbar/index.vue'

const loading = ref(true)
const showSearch = ref(true)
const total = ref(0)
const merchantList = ref<any[]>([])
const open = ref(false)
const loginOpen = ref(false)
const title = ref('')
const queryFormRef = ref<FormInstance>()
const formRef = ref<FormInstance>()
const loginFormRef = ref<FormInstance>()

const queryParams = reactive({
  pageNum: 1,
  pageSize: 10,
  name: null as string | null,
  number: null as string | null,
  linkMan: null as string | null
})

const form = reactive<Record<string, any>>({})
const loginForm = reactive<Record<string, any>>({})

const rules: FormRules = {
  name: [{ required: true, message: '不能为空', trigger: 'blur' }],
  number: [{ required: true, message: '不能为空', trigger: 'blur' }]
}

const loginRules: FormRules = {
  loginName: [{ required: true, message: '登录账号不能为空', trigger: 'blur' }]
}

function getList() {
  loading.value = true
  pageListMerchant(queryParams)
    .then((res: any) => {
      // 后端列表会额外返回“总部自营”（id=0），商户管理页不展示
      merchantList.value = (res.rows || []).filter((item: any) => item.id > 0)
      total.value = res.total || 0
    })
    .finally(() => {
      loading.value = false
    })
}

function handleQuery() {
  queryParams.pageNum = 1
  getList()
}

function resetQuery() {
  queryFormRef.value?.resetFields()
  handleQuery()
}

function resetForm() {
  Object.keys(form).forEach((key) => delete form[key])
  Object.assign(form, {
    id: null,
    name: null,
    number: null,
    usci: null,
    faren: null,
    linkMan: null,
    mobile: null,
    address: null,
    loginName: null,
    loginPwd: null,
    remark: null,
    status: '0'
  })
  formRef.value?.clearValidate()
}

function handleAdd() {
  resetForm()
  title.value = '新增商户'
  open.value = true
}

function handleUpdate(row: any) {
  resetForm()
  getMerchant(row.id).then((res: any) => {
    Object.assign(form, res.data || {})
    form.status = form.status == null ? '0' : String(form.status)
    title.value = '修改商户'
    open.value = true
  })
}

function handleDelete(row: any) {
  ElMessageBox.confirm(`确认删除商户“${row.name || row.id}”？`, '提示', { type: 'warning' })
    .then(() => delMerchant(row.id))
    .then(() => {
      ElMessage.success('删除成功')
      getList()
    })
    .catch(() => {})
}

function handleSetLogin(row: any) {
  Object.assign(loginForm, {
    id: row.id,
    name: row.name,
    loginName: row.loginName || null,
    loginPwd: ''
  })
  loginFormRef.value?.clearValidate()
  loginOpen.value = true
}

function submitForm() {
  formRef.value?.validate().then(() => {
    const api = form.id ? updateMerchant : addMerchant
    api({ ...form }).then(() => {
      ElMessage.success('保存成功')
      open.value = false
      getList()
    })
  }).catch(() => {})
}

function submitLogin() {
  loginFormRef.value?.validate().then(() => {
    setMerchantLoginName({
      id: loginForm.id,
      loginName: loginForm.loginName,
      loginPwd: loginForm.loginPwd
    }).then(() => {
      ElMessage.success('保存成功')
      loginOpen.value = false
      getList()
    })
  }).catch(() => {})
}

function cancel() {
  open.value = false
}

onMounted(() => {
  getList()
})
</script>
