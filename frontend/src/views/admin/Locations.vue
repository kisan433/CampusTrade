<script setup lang="ts">
import { reactive, ref, onMounted } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import {
  createAdminLocation,
  deleteAdminLocation,
  getAdminLocations,
  updateAdminLocation,
  updateAdminLocationStatus,
} from '@/api/admin'
import type { CampusTradeLocation } from '@/api/types'

const loading = ref(false)
const locations = ref<CampusTradeLocation[]>([])
const campusFilter = ref('')

const showDialog = ref(false)
const editingId = ref<number | null>(null)
const form = reactive<{
  campus: string
  area: string
  name: string
  description: string
  sort: number
}>({ campus: '', area: '', name: '', description: '', sort: 0 })

const campusOptions = () => [...new Set(locations.value.map((item) => item.campus))]

const fetchData = async () => {
  loading.value = true
  try {
    const res = await getAdminLocations(campusFilter.value ? { campus: campusFilter.value } : undefined)
    locations.value = res.data
  } finally {
    loading.value = false
  }
}

const openCreate = () => {
  editingId.value = null
  form.campus = ''
  form.area = ''
  form.name = ''
  form.description = ''
  form.sort = 0
  showDialog.value = true
}

const openEdit = (row: CampusTradeLocation) => {
  editingId.value = row.id
  form.campus = row.campus
  form.area = row.area || ''
  form.name = row.name
  form.description = row.description || ''
  form.sort = row.sort
  showDialog.value = true
}

const handleSubmit = async () => {
  if (!form.campus.trim() || !form.name.trim()) {
    ElMessage.warning('校区与交易点名称为必填项')
    return
  }
  const payload = {
    campus: form.campus,
    area: form.area,
    name: form.name,
    description: form.description,
    sort: form.sort,
  }
  if (editingId.value === null) {
    await createAdminLocation(payload)
    ElMessage.success('交易点已新增')
  } else {
    await updateAdminLocation(editingId.value, payload)
    ElMessage.success('交易点已更新')
  }
  showDialog.value = false
  fetchData()
}

const handleToggle = async (row: CampusTradeLocation) => {
  const disable = row.status === 1
  if (disable) {
    await ElMessageBox.confirm(
      `停用后 ${row.name} 不再出现在预约地点选择中，历史预约不受影响。确认停用？`,
      '停用交易点',
      { confirmButtonText: '停用', cancelButtonText: '取消', type: 'warning' },
    )
  }
  await updateAdminLocationStatus(row.id, disable ? 0 : 1)
  ElMessage.success(disable ? '已停用' : '已启用')
  fetchData()
}

const handleDelete = async (row: CampusTradeLocation) => {
  await ElMessageBox.confirm(
    `确认删除交易点「${row.name}」？被商品或交易记录引用过的交易点无法删除，只能停用。`,
    '删除交易点',
    { confirmButtonText: '删除', cancelButtonText: '取消', type: 'warning' },
  )
  await deleteAdminLocation(row.id)
  ElMessage.success('已删除')
  fetchData()
}

onMounted(fetchData)
</script>

<template>
  <div class="admin-locations">
    <h2>校园交易点管理</h2>

    <div class="filter-bar">
      <el-select
        v-model="campusFilter"
        placeholder="全部校区"
        clearable
        style="width: 180px"
        @change="fetchData"
      >
        <el-option v-for="campus in campusOptions()" :key="campus" :label="campus" :value="campus" />
      </el-select>
      <el-button type="primary" @click="openCreate">新增交易点</el-button>
    </div>

    <el-table :data="locations" v-loading="loading" stripe>
      <el-table-column prop="campus" label="校区" width="140" />
      <el-table-column prop="area" label="区域" width="120">
        <template #default="{ row }">{{ row.area || '-' }}</template>
      </el-table-column>
      <el-table-column prop="name" label="交易点" min-width="150" />
      <el-table-column prop="description" label="说明" min-width="180">
        <template #default="{ row }">{{ row.description || '-' }}</template>
      </el-table-column>
      <el-table-column prop="sort" label="排序" width="80" />
      <el-table-column label="状态" width="90">
        <template #default="{ row }">
          <el-tag size="small" :type="row.status === 1 ? 'success' : 'info'">
            {{ row.status === 1 ? '启用' : '停用' }}
          </el-tag>
        </template>
      </el-table-column>
      <el-table-column label="操作" width="200" fixed="right">
        <template #default="{ row }">
          <el-button link type="primary" @click="openEdit(row)">编辑</el-button>
          <el-button
            link
            :type="row.status === 1 ? 'warning' : 'success'"
            @click="handleToggle(row)"
          >
            {{ row.status === 1 ? '停用' : '启用' }}
          </el-button>
          <el-button link type="danger" @click="handleDelete(row)">删除</el-button>
        </template>
      </el-table-column>
    </el-table>

    <el-dialog
      v-model="showDialog"
      :title="editingId === null ? '新增交易点' : '编辑交易点'"
      width="480px"
    >
      <el-form label-width="80px">
        <el-form-item label="校区">
          <el-input v-model="form.campus" maxlength="50" placeholder="例如：东校区" />
        </el-form-item>
        <el-form-item label="区域">
          <el-input v-model="form.area" maxlength="50" placeholder="例如：生活区" />
        </el-form-item>
        <el-form-item label="名称">
          <el-input v-model="form.name" maxlength="100" placeholder="例如：图书馆一楼大厅" />
        </el-form-item>
        <el-form-item label="说明">
          <el-input
            v-model="form.description"
            type="textarea"
            :rows="2"
            maxlength="255"
            placeholder="例如：有监控，人多安全"
          />
        </el-form-item>
        <el-form-item label="排序">
          <el-input-number v-model="form.sort" :min="0" :max="999" />
          <span class="form-tip">数字越小越靠前</span>
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="showDialog = false">取消</el-button>
        <el-button type="primary" @click="handleSubmit">保存</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<style scoped>
.admin-locations h2 {
  margin-bottom: 20px;
}
.filter-bar {
  display: flex;
  gap: 12px;
  margin-bottom: 16px;
}
.form-tip {
  margin-left: 10px;
  font-size: 12px;
  color: #909399;
}
</style>
