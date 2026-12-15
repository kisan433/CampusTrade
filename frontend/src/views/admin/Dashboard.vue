<script setup lang="ts">
import { nextTick, onBeforeUnmount, onMounted, ref } from 'vue'
import { getAdminStats } from '@/api/admin'
import type { AdminStatsVO, DailyCountStatVO } from '@/api/types'
// ECharts 按需引入：只注册用到的图表与组件，避免把整个 echarts 打进包里
import * as echarts from 'echarts/core'
import { GaugeChart, LineChart, PieChart } from 'echarts/charts'
import { GridComponent, LegendComponent, TooltipComponent } from 'echarts/components'
import { CanvasRenderer } from 'echarts/renderers'
import type { EChartsCoreOption } from 'echarts/core'

echarts.use([PieChart, LineChart, GaugeChart, GridComponent, TooltipComponent, LegendComponent, CanvasRenderer])

type ChartInstance = ReturnType<typeof echarts.init>

const loading = ref(false)
const stats = ref<AdminStatsVO | null>(null)

const cards = [
  { key: 'userCount', label: '注册用户', icon: 'User', color: '#409eff' },
  { key: 'productCount', label: '商品总数', icon: 'Goods', color: '#67c23a' },
  { key: 'onSaleCount', label: '在售商品', icon: 'ShoppingCart', color: '#e6a23c' },
  { key: 'pendingProductCount', label: '待审核', icon: 'Warning', color: '#f56c6c' },
  { key: 'completedTradeCount', label: '已完成交易', icon: 'CircleCheck', color: '#67c23a' },
  { key: 'ongoingTradeCount', label: '进行中交易', icon: 'Loading', color: '#409eff' },
  { key: 'pendingReportCount', label: '待处理举报', icon: 'Bell', color: '#f56c6c' },
  { key: 'ratingCount', label: '评价总数', icon: 'ChatDotRound', color: '#e6a23c' },
  { key: 'settledFeeAmount', label: '已结算服务费', icon: 'Money', color: '#67c23a' },
  { key: 'pendingFeeAmount', label: '待结算服务费', icon: 'Wallet', color: '#e6a23c' },
  { key: 'pendingDisputeCount', label: '待处理争议', icon: 'WarningFilled', color: '#f56c6c' },
] as const

const rateRef = ref<HTMLDivElement | null>(null)
const categoryRef = ref<HTMLDivElement | null>(null)
const dailyRef = ref<HTMLDivElement | null>(null)
const productDailyRef = ref<HTMLDivElement | null>(null)
const userDailyRef = ref<HTMLDivElement | null>(null)
let charts: ChartInstance[] = []

const sumOf = (series: DailyCountStatVO[]) => series.reduce((sum, item) => sum + item.count, 0)

const disposeCharts = () => {
  charts.forEach((chart) => chart.dispose())
  charts = []
}

/** 交易成功率：已完成 / 已结束，分母为 0 时后端返回 0.0 */
const renderRate = () => {
  if (!rateRef.value || !stats.value) {
    return
  }
  const chart = echarts.init(rateRef.value)
  const option: EChartsCoreOption = {
    series: [
      {
        type: 'gauge',
        startAngle: 210,
        endAngle: -30,
        min: 0,
        max: 100,
        radius: '92%',
        progress: { show: true, width: 14 },
        axisLine: { lineStyle: { width: 14 } },
        axisTick: { show: false },
        splitLine: { length: 10, lineStyle: { width: 1, color: '#dcdfe6' } },
        axisLabel: { distance: 16, fontSize: 10, color: '#909399' },
        pointer: { width: 4, length: '58%' },
        detail: {
          valueAnimation: true,
          formatter: '{value}%',
          fontSize: 24,
          color: '#303133',
          offsetCenter: [0, '65%'],
        },
        title: { offsetCenter: [0, '92%'], fontSize: 12, color: '#909399' },
        data: [{ value: Number(stats.value.successRate), name: '已完成 / 已结束' }],
      },
    ],
  }
  chart.setOption(option)
  charts.push(chart)
}

/** 商品分类占比：按商品数倒序，饼图配合右侧可滚动图例 */
const renderCategory = () => {
  if (!categoryRef.value || !stats.value) {
    return
  }
  const chart = echarts.init(categoryRef.value)
  const option: EChartsCoreOption = {
    tooltip: { trigger: 'item', formatter: '{b}：{c} 件（{d}%）' },
    legend: { type: 'scroll', orient: 'vertical', right: 0, top: 'middle', itemWidth: 10, itemHeight: 10 },
    series: [
      {
        type: 'pie',
        radius: ['45%', '70%'],
        center: ['36%', '50%'],
        avoidLabelOverlap: true,
        itemStyle: { borderColor: '#fff', borderWidth: 2, borderRadius: 4 },
        label: { show: false },
        emphasis: {
          label: { show: true, fontSize: 14, fontWeight: 'bold', formatter: '{b}\n{c} 件' },
        },
        data: stats.value.categoryDistribution.map((item) => ({
          name: item.categoryName,
          value: item.productCount,
        })),
      },
    ],
  }
  chart.setOption(option)
  charts.push(chart)
}

/**
 * 近 14 天日序列折线图：交易量 / 新增商品 / 新增用户共用一套渲染逻辑。
 * x 轴只显示 MM-DD，避免标签互相压字。
 */
const renderDailySeries = (
  el: HTMLDivElement | null,
  series: DailyCountStatVO[],
  name: string,
  color: string,
  unit: string,
) => {
  if (!el) {
    return
  }
  const chart = echarts.init(el)
  const option: EChartsCoreOption = {
    tooltip: { trigger: 'axis' },
    grid: { left: 44, right: 24, top: 32, bottom: 32 },
    xAxis: {
      type: 'category',
      boundaryGap: false,
      data: series.map((item) => item.date),
      axisLabel: { formatter: (value: string) => value.slice(5), color: '#909399' },
    },
    yAxis: { type: 'value', minInterval: 1, name: unit, nameTextStyle: { color: '#909399' } },
    series: [
      {
        name,
        type: 'line',
        smooth: true,
        symbolSize: 6,
        itemStyle: { color },
        areaStyle: { opacity: 0.15 },
        data: series.map((item) => item.count),
      },
    ],
  }
  chart.setOption(option)
  charts.push(chart)
}

const renderDaily = () => {
  if (!stats.value) {
    return
  }
  renderDailySeries(dailyRef.value, stats.value.dailyTradeCounts, '新增交易', '#409eff', '笔')
  renderDailySeries(productDailyRef.value, stats.value.dailyProductCounts, '新增商品', '#67c23a', '件')
  renderDailySeries(userDailyRef.value, stats.value.dailyUserCounts, '新增用户', '#e6a23c', '人')
}

const renderCharts = () => {
  disposeCharts()
  renderRate()
  renderCategory()
  renderDaily()
}

const handleResize = () => charts.forEach((chart) => chart.resize())

const fetchData = async () => {
  loading.value = true
  try {
    const res = await getAdminStats()
    stats.value = res.data
    // 图表容器要先渲染出来才能拿到宽高，因此等一次 DOM 更新再初始化
    await nextTick()
    renderCharts()
  } finally {
    loading.value = false
  }
}

onMounted(() => {
  window.addEventListener('resize', handleResize)
  fetchData()
})

onBeforeUnmount(() => {
  window.removeEventListener('resize', handleResize)
  disposeCharts()
})
</script>

<template>
  <div class="admin-dashboard" v-loading="loading">
    <div class="page-header">
      <h2>管理概览</h2>
      <el-button link type="primary" @click="fetchData">刷新</el-button>
    </div>

    <el-row :gutter="16" v-if="stats">
      <el-col v-for="card in cards" :key="card.key" :xs="12" :sm="8" :md="6">
        <el-card shadow="hover" class="stat-card">
          <div class="stat-icon" :style="{ background: card.color }">
            <el-icon :size="24" color="#fff"><component :is="card.icon" /></el-icon>
          </div>
          <div class="stat-info">
            <div class="stat-value">{{ stats[card.key] }}</div>
            <div class="stat-label">{{ card.label }}</div>
          </div>
        </el-card>
      </el-col>
    </el-row>

    <el-row :gutter="16" v-if="stats" class="chart-row">
      <el-col :xs="24" :md="16">
        <el-card shadow="never" class="chart-card">
          <template #header>
            <div class="chart-header">
              <span>近 14 天每日交易量</span>
              <span class="chart-sub">按发起时间统计，共 {{ sumOf(stats.dailyTradeCounts) }} 笔</span>
            </div>
          </template>
          <div ref="dailyRef" class="chart chart-line"></div>
        </el-card>
      </el-col>
      <el-col :xs="24" :md="8">
        <el-card shadow="never" class="chart-card">
          <template #header>
            <div class="chart-header">
              <span>交易成功率</span>
              <span class="chart-sub">{{ stats.completedTradeCount }} / {{ stats.finishedTradeCount }}</span>
            </div>
          </template>
          <div ref="rateRef" class="chart chart-gauge"></div>
        </el-card>
      </el-col>
    </el-row>

    <el-row :gutter="16" v-if="stats" class="chart-row">
      <el-col :xs="24" :md="12">
        <el-card shadow="never" class="chart-card">
          <template #header>
            <div class="chart-header">
              <span>近 14 天每日新增商品</span>
              <span class="chart-sub">按发布时间统计，共 {{ sumOf(stats.dailyProductCounts) }} 件</span>
            </div>
          </template>
          <div ref="productDailyRef" class="chart chart-line"></div>
        </el-card>
      </el-col>
      <el-col :xs="24" :md="12">
        <el-card shadow="never" class="chart-card">
          <template #header>
            <div class="chart-header">
              <span>近 14 天用户增长</span>
              <span class="chart-sub">按注册时间统计，共 {{ sumOf(stats.dailyUserCounts) }} 人</span>
            </div>
          </template>
          <div ref="userDailyRef" class="chart chart-line"></div>
        </el-card>
      </el-col>
    </el-row>

    <el-row :gutter="16" v-if="stats" class="chart-row">
      <el-col :span="24">
        <el-card shadow="never" class="chart-card">
          <template #header>
            <div class="chart-header">
              <span>商品分类占比</span>
              <span class="chart-sub">按分类统计全部商品</span>
            </div>
          </template>
          <div ref="categoryRef" class="chart chart-pie"></div>
          <el-empty
            v-if="stats.categoryDistribution.length === 0"
            description="还没有商品数据"
            :image-size="80"
          />
        </el-card>
      </el-col>
    </el-row>
  </div>
</template>

<style scoped>
.page-header {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin-bottom: 24px;
}
.page-header h2 {
  margin: 0;
}
.stat-card {
  margin-bottom: 16px;
}
.stat-card :deep(.el-card__body) {
  display: flex;
  align-items: center;
  gap: 16px;
  padding: 20px;
}
.stat-icon {
  width: 48px;
  height: 48px;
  border-radius: 12px;
  display: flex;
  align-items: center;
  justify-content: center;
  flex-shrink: 0;
}
.stat-value {
  font-size: 24px;
  font-weight: 700;
  color: #303133;
}
.stat-label {
  font-size: 13px;
  color: #909399;
  margin-top: 4px;
}
.chart-row {
  margin-top: 4px;
}
.chart-card {
  margin-bottom: 16px;
}
.chart-header {
  display: flex;
  align-items: baseline;
  justify-content: space-between;
  font-weight: 600;
  color: #303133;
}
.chart-sub {
  font-size: 12px;
  font-weight: 400;
  color: #909399;
}
.chart {
  width: 100%;
}
.chart-line,
.chart-pie {
  height: 320px;
}
.chart-gauge {
  height: 320px;
}
</style>
