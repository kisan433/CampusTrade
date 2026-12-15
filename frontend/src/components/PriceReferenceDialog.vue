<script setup lang="ts">
import type { PriceReferenceVO } from '@/api/types'

defineProps<{
  modelValue: boolean
  result: PriceReferenceVO | null
}>()

const emit = defineEmits<{
  'update:modelValue': [boolean]
}>()
</script>

<template>
  <el-dialog
    :model-value="modelValue"
    title="AI 价格参考"
    width="580px"
    @update:model-value="emit('update:modelValue', $event)"
  >
    <template v-if="result">
      <el-descriptions :column="1" border size="small">
        <el-descriptions-item label="参考区间">
          <template v-if="result.platformMin !== null">
            <span class="range">&yen;{{ result.platformMin }} ~ &yen;{{ result.platformMax }}</span>
            <el-tag size="small" type="info" effect="plain">本平台同类商品 {{ result.platformMatchedCount }} 件</el-tag>
          </template>
          <template v-else>同类样本不足，暂无法给出区间</template>
        </el-descriptions-item>
        <el-descriptions-item label="中位价">
          {{ result.platformMedian !== null ? `¥${result.platformMedian}` : '-' }}
        </el-descriptions-item>
        <el-descriptions-item label="统计口径">{{ result.platformBasis || '-' }}</el-descriptions-item>
      </el-descriptions>

      <p v-if="result.platformConditionRelaxed || result.platformRemovedOutliers > 0" class="price-note">
        <span v-if="result.platformConditionRelaxed">该成色样本不足，已放宽到同类目全部商品统计。</span>
        <span v-if="result.platformRemovedOutliers > 0">已剔除 {{ result.platformRemovedOutliers }} 件明显偏离的离群价。</span>
      </p>

      <p v-if="result.summary" class="price-summary">{{ result.summary }}</p>

      <div class="web-block">
        <h4>多平台价格线索</h4>
        <div v-if="result.webItems.length" class="web-list">
          <div v-for="(item, index) in result.webItems" :key="index" class="web-item">
            <a :href="item.url" target="_blank" rel="noopener" class="web-title">{{ item.title }}</a>
            <span v-if="item.price" class="web-price">&yen;{{ item.price }}</span>
            <span class="web-site">{{ item.site }}</span>
          </div>
        </div>
        <p v-else class="web-hint">{{ result.webSearchHint || '本次没有检索到价格线索' }}</p>
      </div>

      <el-alert type="warning" :closable="false" :title="result.disclaimer" class="price-disclaimer" />
    </template>
    <template #footer>
      <el-button type="primary" @click="emit('update:modelValue', false)">知道了</el-button>
    </template>
  </el-dialog>
</template>

<style scoped>
.range {
  font-size: 18px;
  font-weight: 700;
  color: #f56c6c;
  margin-right: 8px;
}
.price-summary {
  margin: 12px 0 0;
  font-size: 13px;
  line-height: 1.8;
  color: #606266;
}
.price-note {
  margin: 10px 0 0;
  font-size: 12px;
  line-height: 1.7;
  color: #e6a23c;
}
.price-note span + span {
  margin-left: 6px;
}
.web-block {
  margin-top: 16px;
}
.web-block h4 {
  margin: 0 0 8px;
  font-size: 14px;
  color: #303133;
}
.web-item {
  display: flex;
  align-items: baseline;
  gap: 8px;
  padding: 6px 0;
  border-bottom: 1px solid #f5f7fa;
  font-size: 13px;
}
.web-item:last-child {
  border-bottom: none;
}
.web-title {
  flex: 1;
  color: #409eff;
  text-decoration: none;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}
.web-title:hover {
  text-decoration: underline;
}
.web-price {
  color: #f56c6c;
  font-weight: 600;
  flex-shrink: 0;
}
.web-site {
  color: #c0c4cc;
  flex-shrink: 0;
}
.web-hint {
  margin: 0;
  font-size: 12px;
  color: #909399;
}
.price-disclaimer {
  margin-top: 16px;
}
</style>
