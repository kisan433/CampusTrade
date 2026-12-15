<script setup lang="ts">
import { reactive, ref, onMounted } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import {
  createAdminCategory,
  deleteAdminCategory,
  getAdminCategories,
  updateAdminCategory,
  updateAdminCategoryStatus,
} from '@/api/admin'
import type { Category } from '@/api/types'

const loading = ref(false)
const categories = ref<Category[]>([])

const showDialog = ref(false)
const editingId = ref<number | null>(null)
const form = reactive<{ name: string; sort: number }>({ name: '', sort: 0 })

const fetchData = async () => {
  loading.value = true
  try {
    const res = await getAdminCategories()
    categories.value = res.data
  } finally {
    loading.value = false
  }
}

const openCreate = () => {
  editingId.value = null
  form.name = ''
  // 排序号默认排在最后，避免新分类插到最前打乱前台筛选栏
  form.sort = categories.value.length
    ? Math.max(...categories.value.map((item) => item.sort)) + 1
    : 0
  showDialog.value = true
}

const openEdit = (row: Category) => {
  editingId.value = row.id
  form.name = row.name
  form.sort = row.sort
  showDialog.value = true
}

const handleSubmit = async () => {
  if (!form.name.trim()) {
    ElMessage.warning('请填写分类名称')
    return
  }
  if (editingId.value === null) {
    await createAdminCategory({ name: form.name, sort: form.sort })
    ElMessage.success('分类已新增')
  } else {
    await updateAdminCategory(editingId.value, { name: form.name, sort: form.sort })
    ElMessage.success('分类已更新')
  }
  showDialog.value = false
  fetchData()
}

const handleToggle = async (row: Category) => {
  const disable = row.status === 1
  if (disable) {
    await ElMessageBox.confirm(
      `停用后发布商品时不再出现「${row.name}」，已发布商品不受影响。确认停用？`,
      '停用分类',
      { confirmButtonText: '停用', cancelButtonText: '取消', type: 'warning' },
    )
  }
  await updateAdminCategoryStatus(row.id, disable ? 0 : 1)
  ElMessage.success(disable ? '已停用' : '已启用')
  fetchData()
}

const handleDelete = async (row: Category) => {
  await ElMessageBox.confirm(`确认删除分类「${row.name}」？`, '删除分类', {
    confirmButtonText: '删除',
    cancelButtonText: '取消',
    type: 'warning',
  })
  await deleteAdminCategory(row.id)
  ElMessage.success('已删除')
  fetchData()
}

onMounted(fetchData)
</script>

<template>
  <div class="admin-categories">
    <h2>分类管理</h2>

    <div class="filter-bar">
      <el-button type="primary" @click="openCreate">新增分类</el-button>
    </div>

    <el-table :data="categories" v-loading="loading" stripe>
      <el-table-column prop="id" label="ID" width="70" />
      <el-table-column prop="name" label="分类名称" min-width="160" />
      <el-table-column prop="sort" label="排序" width="90" />
      <el-table-column label="状态" width="90">
        <template #default="{ row }">
          <el-tag size="small" :type="row.status === 1 ? 'success' : 'info'">
            {{ row.status === 1 ? '启用' : '停用' }}
          </el-tag>
        </template>
      </el-table-column>
      <el-table-column prop="createdAt" label="创建时间" width="170" />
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

    <el-dialog v-model="showDialog" :title="editingId === null ? '新增分类' : '编辑分类'" width="420px">
      <el-form label-width="80px">
        <el-form-item label="名称">
          <el-input v-model="form.name" maxlength="50" placeholder="例如：数码产品" />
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
.admin-categories h2 {
  margin-bottom: 20px;
}
.filter-bar {
  margin-bottom: 16px;
}
.form-tip {
  margin-left: 10px;
  font-size: 12px;
  color: #909399;
}
</style>
