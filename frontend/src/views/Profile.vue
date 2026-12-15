<script setup lang="ts">
import { ref, reactive, onMounted } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { useUserStore } from '@/stores/user'
import { updateProfile, updatePassword } from '@/api/auth'
import { uploadImage } from '@/api/file'
import type { FormInstance, UploadRequestOptions } from 'element-plus'
import {
  createPaymentAccount, deletePaymentAccount, getMyPaymentAccounts,
  setDefaultPaymentAccount, updatePaymentAccount,
} from '@/api/payment'
import type { PaymentAccountSaveRequest, PaymentAccountVO, PaymentChannel } from '@/api/types'

const userStore = useUserStore()
const activeTab = ref('profile')

// ---- 收款方式：线上交易时平台把账号转给买家，本页一律脱敏展示 ----
const payAccounts = ref<PaymentAccountVO[]>([])
const payAccountsLoading = ref(false)
const showAccountDialog = ref(false)
const editingAccountId = ref<number | null>(null)
const accountFormRef = ref<FormInstance>()
const accountForm = reactive<PaymentAccountSaveRequest>({
  channel: 'ALIPAY',
  accountNo: '',
  accountName: '',
  isDefault: false,
})

const channelOptions: { label: string; value: PaymentChannel }[] = [
  { label: '支付宝', value: 'ALIPAY' },
  { label: '微信', value: 'WECHAT' },
  { label: '银行卡', value: 'BANK' },
  { label: '其他', value: 'OTHER' },
]

const accountRules = {
  accountNo: [{ required: true, message: '请填写收款账号', trigger: 'blur' }],
  accountName: [{ required: true, message: '请填写户名，便于买家核对', trigger: 'blur' }],
}

const loadPayAccounts = async () => {
  payAccountsLoading.value = true
  try {
    payAccounts.value = (await getMyPaymentAccounts()).data
  } finally {
    payAccountsLoading.value = false
  }
}

const openAccountDialog = (row?: PaymentAccountVO) => {
  editingAccountId.value = row ? row.id : null
  accountForm.channel = row?.channel ?? 'ALIPAY'
  // 账号不回显：后端只返回脱敏值，编辑时要求重新填写完整账号
  accountForm.accountNo = ''
  accountForm.accountName = row?.accountName ?? ''
  accountForm.isDefault = row?.isDefault ?? payAccounts.value.length === 0
  showAccountDialog.value = true
}

const submitAccount = async () => {
  await accountFormRef.value?.validate()
  if (editingAccountId.value === null) {
    await createPaymentAccount({ ...accountForm })
    ElMessage.success('收款方式已添加')
  } else {
    await updatePaymentAccount(editingAccountId.value, { ...accountForm })
    ElMessage.success('收款方式已更新')
  }
  showAccountDialog.value = false
  loadPayAccounts()
}

const handleSetDefault = async (row: PaymentAccountVO) => {
  await setDefaultPaymentAccount(row.id)
  ElMessage.success('已设为默认收款方式')
  loadPayAccounts()
}

const handleDeleteAccount = async (row: PaymentAccountVO) => {
  await ElMessageBox.confirm(
    `确认删除${row.channelLabel} ${row.accountNoMasked}？`,
    '删除收款方式',
    { confirmButtonText: '删除', cancelButtonText: '取消', type: 'warning' },
  )
  await deletePaymentAccount(row.id)
  ElMessage.success('已删除')
  loadPayAccounts()
}

const profileForm = reactive({
  nickname: '',
  phone: '',
})

const passwordForm = reactive({
  oldPassword: '',
  newPassword: '',
  confirmPassword: '',
})

const profileLoading = ref(false)
const passwordLoading = ref(false)
const profileFormRef = ref<FormInstance>()
const passwordFormRef = ref<FormInstance>()

const profileRules = {
  nickname: [{ required: true, message: '请输入昵称', trigger: 'blur' }],
}

const passwordRules = {
  oldPassword: [{ required: true, message: '请输入旧密码', trigger: 'blur' }],
  newPassword: [
    { required: true, message: '请输入新密码', trigger: 'blur' },
    { min: 6, message: '密码长度不能少于6位', trigger: 'blur' },
  ],
  confirmPassword: [
    { required: true, message: '请确认新密码', trigger: 'blur' },
    {
      validator: (_: any, value: string, callback: any) => {
        if (value !== passwordForm.newPassword) callback(new Error('两次密码不一致'))
        else callback()
      },
      trigger: 'blur',
    },
  ],
}

const handleUpdateProfile = async () => {
  if (!profileFormRef.value) return
  await profileFormRef.value.validate()
  profileLoading.value = true
  try {
    const res = await updateProfile(profileForm)
    userStore.userInfo = res.data
    ElMessage.success('资料已更新')
  } finally {
    profileLoading.value = false
  }
}

const avatarUploading = ref(false)

const handleAvatarUpload = async (options: UploadRequestOptions) => {
  avatarUploading.value = true
  try {
    const up = await uploadImage(options.file as File)
    const res = await updateProfile({
      nickname: profileForm.nickname,
      phone: profileForm.phone,
      avatar: up.data,
    })
    userStore.userInfo = res.data
    ElMessage.success('头像已更新')
  } finally {
    avatarUploading.value = false
  }
}

const handleUpdatePassword = async () => {
  if (!passwordFormRef.value) return
  await passwordFormRef.value.validate()
  passwordLoading.value = true
  try {
    await updatePassword({
      oldPassword: passwordForm.oldPassword,
      newPassword: passwordForm.newPassword,
    })
    ElMessage.success('密码已修改，请重新登录')
    userStore.logout()
  } finally {
    passwordLoading.value = false
  }
}

onMounted(() => {
  if (userStore.userInfo) {
    profileForm.nickname = userStore.userInfo.nickname || ''
    profileForm.phone = userStore.userInfo.phone || ''
  }
  loadPayAccounts()
})
</script>

<template>
  <div class="profile-page">
    <h2>个人中心</h2>

    <el-tabs v-model="activeTab" style="max-width: 500px">
      <el-tab-pane label="基本资料" name="profile">
        <el-form :model="profileForm" :rules="profileRules" ref="profileFormRef" label-width="80px">
          <el-form-item label="头像">
            <div class="avatar-row">
              <el-avatar :size="64" :src="userStore.userInfo?.avatar || undefined">
                {{ userStore.userInfo?.nickname?.charAt(0) || '?' }}
              </el-avatar>
              <el-upload :show-file-list="false" :http-request="handleAvatarUpload" accept="image/jpeg,image/png,image/webp">
                <el-button size="small" :loading="avatarUploading">更换头像</el-button>
              </el-upload>
            </div>
          </el-form-item>
          <el-form-item label="用户名">
            <el-input :model-value="userStore.userInfo?.username" disabled />
          </el-form-item>
          <el-form-item label="角色">
            <el-tag>{{ userStore.userInfo?.role }}</el-tag>
          </el-form-item>
          <el-form-item label="昵称" prop="nickname">
            <el-input v-model="profileForm.nickname" />
          </el-form-item>
          <el-form-item label="手机号" prop="phone">
            <el-input v-model="profileForm.phone" placeholder="可选" />
          </el-form-item>
          <el-form-item>
            <el-button type="primary" @click="handleUpdateProfile" :loading="profileLoading">保存</el-button>
          </el-form-item>
        </el-form>
      </el-tab-pane>

      <el-tab-pane label="修改密码" name="password">
        <el-form :model="passwordForm" :rules="passwordRules" ref="passwordFormRef" label-width="80px">
          <el-form-item label="旧密码" prop="oldPassword">
            <el-input v-model="passwordForm.oldPassword" type="password" show-password />
          </el-form-item>
          <el-form-item label="新密码" prop="newPassword">
            <el-input v-model="passwordForm.newPassword" type="password" show-password />
          </el-form-item>
          <el-form-item label="确认密码" prop="confirmPassword">
            <el-input v-model="passwordForm.confirmPassword" type="password" show-password />
          </el-form-item>
          <el-form-item>
            <el-button type="primary" @click="handleUpdatePassword" :loading="passwordLoading">修改密码</el-button>
          </el-form-item>
        </el-form>
      </el-tab-pane>

      <el-tab-pane label="收款方式" name="payment">
        <el-alert
          type="info"
          :closable="false"
          show-icon
          title="这里是平台向卖家放款的收款账户"
          description="买家付款进入平台担保（模拟），交易完成或超时自动确认后，平台按此账户放款给卖家。账号不会展示给买家，只用于放款核对；平台不代收资金，无需提现。"
          class="pay-alert"
        />

        <el-button type="primary" size="small" class="pay-add" @click="openAccountDialog()">
          添加收款方式
        </el-button>

        <el-table :data="payAccounts" v-loading="payAccountsLoading" stripe>
          <el-table-column prop="channelLabel" label="渠道" width="100" />
          <el-table-column prop="accountNoMasked" label="账号（脱敏）" min-width="160" />
          <el-table-column prop="accountName" label="户名" width="120" />
          <el-table-column label="默认" width="90">
            <template #default="{ row }">
              <el-tag v-if="row.isDefault" size="small" type="success">默认</el-tag>
              <span v-else class="muted">-</span>
            </template>
          </el-table-column>
          <el-table-column label="操作" width="210" fixed="right">
            <template #default="{ row }">
              <el-button v-if="!row.isDefault" link type="primary" @click="handleSetDefault(row)">
                设为默认
              </el-button>
              <el-button link type="primary" @click="openAccountDialog(row)">编辑</el-button>
              <el-button link type="danger" @click="handleDeleteAccount(row)">删除</el-button>
            </template>
          </el-table-column>
        </el-table>

        <el-dialog
          v-model="showAccountDialog"
          :title="editingAccountId === null ? '添加收款方式' : '编辑收款方式'"
          width="440px"
        >
          <el-form :model="accountForm" :rules="accountRules" ref="accountFormRef" label-width="80px">
            <el-form-item label="渠道">
              <el-select v-model="accountForm.channel" style="width: 100%">
                <el-option
                  v-for="opt in channelOptions"
                  :key="opt.value"
                  :label="opt.label"
                  :value="opt.value"
                />
              </el-select>
            </el-form-item>
            <el-form-item label="账号" prop="accountNo">
              <el-input
                v-model="accountForm.accountNo"
                placeholder="支付宝/微信账号或银行卡号"
              />
            </el-form-item>
            <el-form-item label="户名" prop="accountName">
              <el-input
                v-model="accountForm.accountName"
                maxlength="50"
                placeholder="真实姓名，便于买家转账前核对"
              />
            </el-form-item>
            <el-form-item label="设为默认">
              <el-switch v-model="accountForm.isDefault" />
            </el-form-item>
          </el-form>
          <template #footer>
            <el-button @click="showAccountDialog = false">取消</el-button>
            <el-button type="primary" @click="submitAccount">保存</el-button>
          </template>
        </el-dialog>
      </el-tab-pane>
    </el-tabs>
  </div>
</template>

<style scoped>
.profile-page h2 {
  margin-bottom: 24px;
}
.avatar-row {
  display: flex;
  align-items: center;
  gap: 16px;
}
.pay-alert {
  margin-bottom: 12px;
}
.pay-add {
  margin-bottom: 12px;
}
.muted {
  color: #c0c4cc;
}
</style>
