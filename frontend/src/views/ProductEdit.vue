<script setup lang="ts">
import { ref, reactive, onMounted } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { getProductDetail, updateProduct } from '@/api/product'
import { optimizeProductDescription, recognizeProductImages } from '@/api/ai'
import { getPriceReference } from '@/api/ai'
import { getCategories, getLocations } from '@/api/category'
import { uploadImage } from '@/api/file'
import type {
  CampusTradeLocation,
  Category,
  PriceReferenceVO,
  ProductDraftSuggestionVO,
} from '@/api/types'
import type { FormInstance } from 'element-plus'
import PriceReferenceDialog from '@/components/PriceReferenceDialog.vue'

const route = useRoute()
const router = useRouter()
const loading = ref(false)
const formRef = ref<FormInstance>()
const categories = ref<Category[]>([])
const locations = ref<CampusTradeLocation[]>([])
const uploadedImages = ref<string[]>([])
/** 被退回的商品：把管理员的退回理由与修改意见直接摆在表单上方 */
const rejectNotice = ref<{ reason: string; advice: string } | null>(null)

const conditions = ['全新', '99新', '95新', '9成新', '8成新', '7成新及以下'] as const

const aiLoading = ref(false)

/** AI 图片识别（多模态）：先出草稿弹窗，卖家点「采用」才填表 */
const aiImageLoading = ref(false)

/** AI 价格参考：改价前看一眼同类行情 */
const priceVisible = ref(false)
const priceLoading = ref(false)
const priceResult = ref<PriceReferenceVO | null>(null)

const handlePriceReference = async () => {
  if (priceLoading.value) return
  if (!form.title.trim()) {
    ElMessage.warning('请先填写商品名称')
    return
  }
  priceLoading.value = true
  try {
    const res = await getPriceReference({
      title: form.title,
      categoryId: form.categoryId,
      condition: form.condition || null,
    })
    priceResult.value = res.data
    priceVisible.value = true
  } catch {
    /* 失败提示由拦截器处理 */
  } finally {
    priceLoading.value = false
  }
}
const showAiDraft = ref(false)
const aiDraft = ref<ProductDraftSuggestionVO | null>(null)
const aiFieldLabels: Record<string, string> = {
  title: '商品名称',
  categoryName: '分类',
  condition: '成色',
  usageDuration: '使用时长',
  description: '商品描述',
  defectDescription: '瑕疵说明',
  accessoryDescription: '配件情况',
}

const form = reactive({
  title: '',
  categoryId: null as number | null,
  price: null as number | null,
  condition: '',
  usageDuration: '',
  description: '',
  defectDescription: '',
  accessoryDescription: '',
  originalPackage: 0,
  negotiable: 0,
  locationText: '',
  campusId: null as number | null,
})

const rules = {
  title: [{ required: true, message: '请输入商品名称', trigger: 'blur' }],
  categoryId: [{ required: true, message: '请选择分类', trigger: 'change' }],
  price: [{ required: true, message: '请输入价格', trigger: 'blur' }],
  condition: [{ required: true, message: '请选择成色', trigger: 'change' }],
}

const handleImageUpload = async (file: File) => {
  if (uploadedImages.value.length >= 5) {
    ElMessage.warning('最多上传5张图片')
    return false
  }
  try {
    const res = await uploadImage(file)
    uploadedImages.value.push(res.data)
  } catch { /* handled */ }
  return false
}

const removeImage = (idx: number) => {
  uploadedImages.value.splice(idx, 1)
}

/**
 * AI 优化描述（SRS 21.1）：结果只填进输入框，卖家改完再保存。
 * AI 不可用时后端返回 503，拦截器提示，原有内容不受影响。
 */
const handleOptimizeDescription = async () => {
  if (!form.title.trim()) {
    ElMessage.warning('请先填写商品名称')
    return
  }
  aiLoading.value = true
  try {
    const res = await optimizeProductDescription({
      title: form.title,
      categoryName: categories.value.find((c) => c.id === form.categoryId)?.name ?? null,
      condition: form.condition || null,
      usageDuration: form.usageDuration || null,
      description: form.description || null,
      defectDescription: form.defectDescription || null,
      accessoryDescription: form.accessoryDescription || null,
    })
    form.description = res.data
    ElMessage.success('已生成建议描述，请核对内容属实后再保存')
  } catch {
    /* 失败提示由拦截器统一处理 */
  } finally {
    aiLoading.value = false
  }
}

/** 图片识别：上传的是本站图片，后端读取后交给多模态模型，返回待确认的草稿 */
const handleRecognizeImages = async () => {
  if (uploadedImages.value.length === 0) {
    ElMessage.warning('请先上传商品图片')
    return
  }
  aiImageLoading.value = true
  try {
    const res = await recognizeProductImages(uploadedImages.value)
    aiDraft.value = res.data
    showAiDraft.value = true
  } catch {
    /* 失败提示由拦截器处理，表单保持原样 */
  } finally {
    aiImageLoading.value = false
  }
}

const applyAiDraft = () => {
  const draft = aiDraft.value
  if (!draft) return
  // 只看有值的字段：null 表示照片里看不出来，留给卖家自己填
  if (draft.title) form.title = draft.title
  if (draft.categoryId) form.categoryId = draft.categoryId
  if (draft.condition) form.condition = draft.condition
  if (draft.usageDuration) form.usageDuration = draft.usageDuration
  if (draft.description) form.description = draft.description
  if (draft.defectDescription) form.defectDescription = draft.defectDescription
  if (draft.accessoryDescription) form.accessoryDescription = draft.accessoryDescription
  showAiDraft.value = false
  ElMessage.success('已填入表单，请核对后再保存')
}

const handleSubmit = async () => {
  if (!formRef.value) return
  // validate() 校验不通过时是 reject，这里转成布尔值避免未捕获的 Promise 报错
  const valid = await formRef.value.validate().catch(() => false)
  if (!valid) return
  loading.value = true
  try {
    const id = Number(route.params.id)
    // campusId 必须每次都发：后端按"提交了什么就是什么"落库，
    // 不传等于清空（详见 ProductServiceImpl.updateProduct 的说明）
    await updateProduct(id, {
      ...form,
      imageUrls: uploadedImages.value.length > 0 ? uploadedImages.value : undefined,
    })
    ElMessage.success('保存成功')
    router.push(`/products/${id}`)
  } finally {
    loading.value = false
  }
}

onMounted(async () => {
  const id = Number(route.params.id)
  const [detailRes, catRes, locationRes] = await Promise.all([
    getProductDetail(id),
    getCategories(),
    getLocations(),
  ])
  const d = detailRes.data
  form.title = d.title
  form.categoryId = d.categoryId
  form.price = d.price
  form.condition = d.condition
  form.usageDuration = d.usageDuration || ''
  form.description = d.description || ''
  form.defectDescription = d.defectDescription || ''
  form.accessoryDescription = d.accessoryDescription || ''
  form.originalPackage = d.originalPackage
  form.negotiable = d.negotiable
  form.locationText = d.locationText || ''
  form.campusId = d.campusId ?? null
  uploadedImages.value = [...(d.images || [])]
  categories.value = catRes.data
  locations.value = locationRes.data
  rejectNotice.value = d.status === 'REJECTED'
    ? { reason: d.rejectReason || '', advice: d.rejectAdvice || '' }
    : null
})
</script>

<template>
  <div class="edit-page">
    <h2>编辑商品</h2>
    <el-alert
      v-if="rejectNotice"
      type="error"
      :closable="false"
      class="reject-notice"
      title="该商品已被退回，请按修改意见调整后保存，保存后会重新提交审核"
    >
      <p>退回理由：{{ rejectNotice.reason || '（未填写）' }}</p>
      <p>修改意见：{{ rejectNotice.advice || '（未填写）' }}</p>
    </el-alert>
    <el-form ref="formRef" :model="form" :rules="rules" label-width="100px" style="max-width: 640px">
      <el-form-item label="商品名称" prop="title">
        <el-input v-model="form.title" maxlength="50" show-word-limit />
      </el-form-item>

      <el-form-item label="分类" prop="categoryId">
        <el-select v-model="form.categoryId" placeholder="请选择分类" style="width: 100%">
          <el-option v-for="c in categories" :key="c.id" :label="c.name" :value="c.id" />
        </el-select>
      </el-form-item>

      <el-form-item label="价格" prop="price">
        <div class="price-field">
          <el-input-number v-model="form.price" :min="0" :precision="2" style="width: 100%" />
          <el-button size="small" :loading="priceLoading" @click="handlePriceReference">
            AI 估价参考
          </el-button>
        </div>
      </el-form-item>

      <el-form-item label="成色" prop="condition">
        <el-select v-model="form.condition" style="width: 100%">
          <el-option v-for="c in conditions" :key="c" :label="c" :value="c" />
        </el-select>
      </el-form-item>

      <el-form-item label="使用时长">
        <el-input v-model="form.usageDuration" />
      </el-form-item>

      <el-form-item label="商品描述">
        <div class="ai-field">
          <el-input v-model="form.description" type="textarea" :rows="4" />
          <div class="ai-actions">
            <el-button size="small" :loading="aiLoading" @click="handleOptimizeDescription">
              AI 优化描述
            </el-button>
            <span class="ai-tip">AI 只做文字整理，可能漏项或不准，请核对后再保存</span>
          </div>
        </div>
      </el-form-item>

      <el-form-item label="瑕疵说明">
        <el-input v-model="form.defectDescription" type="textarea" :rows="2" />
      </el-form-item>

      <el-form-item label="配件说明">
        <el-input v-model="form.accessoryDescription" type="textarea" :rows="2" />
      </el-form-item>

      <el-form-item label="原装包装">
        <el-switch v-model="form.originalPackage" :active-value="1" :inactive-value="0" />
      </el-form-item>

      <el-form-item label="可议价">
        <el-switch v-model="form.negotiable" :active-value="1" :inactive-value="0" />
      </el-form-item>

      <el-form-item label="交易地点">
        <el-input v-model="form.locationText" />
      </el-form-item>

      <el-form-item label="校园交易点">
        <el-select
          v-model="form.campusId"
          placeholder="选择校内常用交易点（可选）"
          clearable
          style="width: 100%"
        >
          <el-option
            v-for="loc in locations"
            :key="loc.id"
            :label="loc.area ? `${loc.campus} · ${loc.name}（${loc.area}）` : `${loc.campus} · ${loc.name}`"
            :value="loc.id"
          />
        </el-select>
      </el-form-item>

      <el-form-item label="商品图片">
        <div class="image-upload">
          <div class="preview-list">
            <div v-for="(img, idx) in uploadedImages" :key="idx" class="preview-item">
              <img :src="img" />
              <el-button class="remove-btn" type="danger" size="small" circle @click="removeImage(idx)">
                <el-icon><Close /></el-icon>
              </el-button>
            </div>
          </div>
          <el-upload
            v-if="uploadedImages.length < 5"
            :show-file-list="false"
            :before-upload="handleImageUpload"
            accept="image/jpeg,image/png,image/webp"
          >
            <el-button type="primary" plain>上传图片 ({{ uploadedImages.length }}/5)</el-button>
          </el-upload>
          <div class="ai-actions">
            <el-button
              size="small"
              :disabled="uploadedImages.length === 0"
              :loading="aiImageLoading"
              @click="handleRecognizeImages"
            >
              AI 识别图片
            </el-button>
            <span class="ai-tip">按现有照片重新生成商品信息草稿，采用前请核对</span>
          </div>
        </div>
      </el-form-item>

      <el-form-item>
        <el-button type="primary" @click="handleSubmit" :loading="loading" size="large">保存</el-button>
        <el-button @click="router.back()" size="large">取消</el-button>
      </el-form-item>
    </el-form>

    <el-dialog v-model="showAiDraft" title="AI 识别结果" width="560px">
      <template v-if="aiDraft">
        <el-alert
          type="info"
          :closable="false"
          title="以下内容由 AI 根据照片推测，可能不准确，请核对后再采用。"
        />
        <el-descriptions :column="1" border size="small" class="ai-draft">
          <el-descriptions-item v-if="aiDraft.title" label="建议名称">{{ aiDraft.title }}</el-descriptions-item>
          <el-descriptions-item v-if="aiDraft.categoryName" label="建议分类">
            {{ aiDraft.categoryName }}
            <el-tag v-if="!aiDraft.categoryId" size="small" type="warning">需手动选择</el-tag>
          </el-descriptions-item>
          <el-descriptions-item v-if="aiDraft.condition" label="建议成色">{{ aiDraft.condition }}</el-descriptions-item>
          <el-descriptions-item v-if="aiDraft.usageDuration" label="使用时长">{{ aiDraft.usageDuration }}</el-descriptions-item>
          <el-descriptions-item v-if="aiDraft.description" label="商品描述">{{ aiDraft.description }}</el-descriptions-item>
          <el-descriptions-item v-if="aiDraft.defectDescription" label="瑕疵说明">{{ aiDraft.defectDescription }}</el-descriptions-item>
          <el-descriptions-item v-if="aiDraft.accessoryDescription" label="配件情况">{{ aiDraft.accessoryDescription }}</el-descriptions-item>
        </el-descriptions>
        <p v-if="aiDraft.uncertainFields.length" class="ai-uncertain">
          照片里看不出来的字段（不会自动填写）：
          {{ aiDraft.uncertainFields.map((f) => aiFieldLabels[f] || f).join('、') }}
        </p>
      </template>
      <template #footer>
        <el-button @click="showAiDraft = false">取消</el-button>
        <el-button type="primary" @click="applyAiDraft">采用并填入表单</el-button>
      </template>
    </el-dialog>

    <PriceReferenceDialog v-model="priceVisible" :result="priceResult" />
  </div>
</template>

<style scoped>
.edit-page {
  max-width: 700px;
  margin: 0 auto;
}
.edit-page h2 {
  margin-bottom: 24px;
}
.reject-notice {
  max-width: 640px;
  margin-bottom: 16px;
}
.reject-notice p {
  margin: 4px 0 0;
  line-height: 1.6;
}
.image-upload {
  display: flex;
  flex-direction: column;
  gap: 12px;
}
.ai-field {
  width: 100%;
}
.price-field {
  display: flex;
  align-items: center;
  gap: 10px;
  width: 100%;
}
.ai-actions {
  display: flex;
  align-items: center;
  gap: 10px;
  margin-top: 8px;
}
.ai-tip {
  font-size: 12px;
  color: #909399;
}
.ai-draft {
  margin-top: 12px;
}
.ai-uncertain {
  margin: 12px 0 0;
  font-size: 12px;
  line-height: 1.6;
  color: #e6a23c;
}
.preview-list {
  display: flex;
  gap: 8px;
  flex-wrap: wrap;
}
.preview-item {
  position: relative;
  width: 80px;
  height: 80px;
}
.preview-item img {
  width: 100%;
  height: 100%;
  object-fit: cover;
  border-radius: 4px;
}
.remove-btn {
  position: absolute;
  top: -8px;
  right: -8px;
}
</style>
