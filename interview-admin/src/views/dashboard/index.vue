<script setup lang="ts">
import { computed, nextTick, onBeforeUnmount, onMounted, ref } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import * as echarts from 'echarts/core'
import { BarChart, LineChart } from 'echarts/charts'
import { GridComponent, LegendComponent, TooltipComponent } from 'echarts/components'
import { CanvasRenderer } from 'echarts/renderers'
import { getDashboardStats, type DashboardStats } from '@/api/admin'

/** 按需引入：柱状 + 折线组合图，避免把整个 echarts 打进包里 */
echarts.use([BarChart, LineChart, GridComponent, TooltipComponent, LegendComponent, CanvasRenderer])

const router = useRouter()

const loading = ref(false)
const stats = ref<DashboardStats | null>(null)

/** 四个数字卡：约面总数 → 待面试 → 进行中 → 已完成 */
const statCards = computed(() => {
  const s = stats.value
  return [
    {
      label: '约面总数',
      value: s?.totalAppointments ?? 0,
      sub: '已创建约面的候选人',
      icon: 'Ticket',
      color: '#1e4266',
      bg: '#e6ebef',
    },
    {
      label: '待面试',
      value: s?.awaitingExam ?? 0,
      sub: '已有邀请码，等人进考场',
      icon: 'Calendar',
      color: '#a8762a',
      bg: '#f7ecd9',
    },
    {
      label: '进行中',
      value: s?.inProgress ?? 0,
      sub: '此刻正在答题',
      icon: 'Timer',
      color: '#3f6e93',
      bg: '#e8eef3',
    },
    {
      label: '已完成',
      value: s?.finished ?? 0,
      sub: '考完的人数',
      icon: 'CircleCheck',
      color: '#4a7a4e',
      bg: '#e8efe4',
    },
  ]
})

const completionTrend = computed(() => stats.value?.completionTrend ?? [])
const completedInWindow = computed(() => {
  const list = completionTrend.value
  return list.length ? (list[list.length - 1]?.total ?? 0) : 0
})

const shortcuts = [
  { title: '约面管理', desc: '安排候选人面试', icon: 'AlarmClock', path: '/interview/appointment' },
  { title: '面试记录', desc: '看谁考完、查看回放', icon: 'Tickets', path: '/interview/record' },
  { title: 'AI 考试配置', desc: '配置方向/音色/时长', icon: 'Setting', path: '/ai/exam-config' },
  { title: 'API Key 配置', desc: '配置并测试全局模型', icon: 'Key', path: '/ai/api-key' },
]

const trendEl = ref<HTMLElement>()
let trendChart: echarts.ECharts | null = null
let observer: ResizeObserver | null = null

onMounted(async () => {
  await load()
  await nextTick()
  initChart()
  observer = new ResizeObserver(() => trendChart?.resize())
  if (trendEl.value) observer.observe(trendEl.value)
})

onBeforeUnmount(() => {
  observer?.disconnect()
  trendChart?.dispose()
})

async function load() {
  loading.value = true
  try {
    stats.value = await getDashboardStats()
  } catch (e) {
    ElMessage.error(e instanceof Error ? e.message : '统计加载失败')
  } finally {
    loading.value = false
  }
}

function initChart() {
  // 没数据时容器被 v-show 隐藏，尺寸为 0，先不初始化
  if (!trendEl.value || !completedInWindow.value) return
  trendChart = echarts.init(trendEl.value)
  trendChart.setOption(buildTrendOption())
}

/** 单一组合图：柱 = 当日完成人数，折线 = 累计完成人数（看每天多少、整体趋势） */
function buildTrendOption() {
  const days = completionTrend.value
  const today = days[days.length - 1]?.date
  return {
    legend: {
      top: 0,
      right: 8,
      itemWidth: 12,
      itemHeight: 8,
      textStyle: { color: '#7d8694', fontSize: 12 },
      data: ['当日完成', '累计完成'],
    },
    grid: { left: 10, right: 14, top: 36, bottom: 6, containLabel: true },
    tooltip: {
      trigger: 'axis',
      axisPointer: { type: 'shadow' },
      formatter: (params: any) => {
        const list = Array.isArray(params) ? params : [params]
        const day = days[list[0]?.dataIndex]
        if (!day) return ''
        return `${day.date}<br/>当日完成：<b>${day.count}</b> 人<br/>累计完成：<b>${day.total}</b> 人`
      },
    },
    xAxis: {
      type: 'category',
      data: days.map((d) => d.label),
      axisTick: { show: false },
      axisLine: { lineStyle: { color: '#e6dfd0' } },
      axisLabel: {
        color: '#4a453a',
        fontSize: 11,
        interval: 0,
        formatter: (value: string) => value.slice(3),
      },
    },
    yAxis: [
      {
        type: 'value',
        name: '当日',
        minInterval: 1,
        nameTextStyle: { color: '#8a8274', fontSize: 11 },
        splitLine: { lineStyle: { color: '#efe9db' } },
        axisLabel: { color: '#8a8274', fontSize: 12 },
      },
      {
        type: 'value',
        name: '累计',
        minInterval: 1,
        nameTextStyle: { color: '#8a8274', fontSize: 11 },
        splitLine: { show: false },
        axisLabel: { color: '#8a8274', fontSize: 12 },
      },
    ],
    series: [
      {
        name: '当日完成',
        type: 'bar',
        barMaxWidth: 26,
        yAxisIndex: 0,
        data: days.map((d) => ({
          value: d.count,
          itemStyle: {
            borderRadius: [4, 4, 0, 0],
            color: d.date === today ? '#1e4266' : '#8fa9c0',
          },
        })),
        label: {
          show: true,
          position: 'top',
          color: '#4a453a',
          fontSize: 11,
          formatter: (p: any) => (p.value ? String(p.value) : ''),
        },
      },
      {
        name: '累计完成',
        type: 'line',
        yAxisIndex: 1,
        smooth: true,
        symbol: 'circle',
        symbolSize: 6,
        lineStyle: { width: 2, color: '#a8762a' },
        itemStyle: { color: '#a8762a' },
        data: days.map((d) => d.total),
      },
    ],
  }
}

function go(path: string) {
  router.push(path)
}
</script>

<template>
  <div v-loading="loading" class="page">
    <!-- 四个数字卡：一条链路走到底 -->
    <div class="stat-row">
      <el-card v-for="item in statCards" :key="item.label" shadow="never" class="stat-card">
        <div class="stat-inner">
          <div class="stat-icon" :style="{ background: item.bg, color: item.color }">
            <el-icon :size="18"><component :is="item.icon" /></el-icon>
          </div>
          <div class="stat-text">
            <p class="stat-label">{{ item.label }}</p>
            <p class="stat-value">{{ item.value }}</p>
            <p class="stat-sub">{{ item.sub }}</p>
          </div>
        </div>
      </el-card>
    </div>

    <!-- 唯一图表：近 14 天完成人数 + 累计趋势 -->
    <div class="chart-row">
      <el-card shadow="never" class="page-card chart-card">
        <template #header>
          <div class="card-head">
            <span class="table-title">近 14 天面试完成趋势</span>
            <span class="card-tip">
              柱：当日完成人数 · 折线：累计完成人数<template v-if="completedInWindow"> · 累计 {{ completedInWindow }} 人</template>
            </span>
          </div>
        </template>
        <div v-show="completedInWindow" ref="trendEl" class="chart"></div>
        <div v-if="!completedInWindow" class="chart-empty">
          还没有完成的面试记录，考完后这里会展示每日完成人数与累计趋势
        </div>
      </el-card>
    </div>

    <!-- 快捷入口：四个独立卡片 -->
    <div class="shortcut-row">
      <el-card
        v-for="item in shortcuts"
        :key="item.path"
        shadow="never"
        class="shortcut-card"
        @click="go(item.path)"
      >
        <span class="shortcut-icon">
          <el-icon :size="16"><component :is="item.icon" /></el-icon>
        </span>
        <div class="shortcut-text">
          <p class="shortcut-title">{{ item.title }}</p>
          <p class="shortcut-desc">{{ item.desc }}</p>
        </div>
      </el-card>
    </div>
  </div>
</template>

<style scoped>
/* 整页刚好占满可视区：数字区与快捷入口固定，图表吃掉剩余高度 */
.page {
  height: 100%;
  min-height: 0;
}

.stat-row {
  display: grid;
  grid-template-columns: repeat(4, minmax(0, 1fr));
  gap: 16px;
  flex-shrink: 0;
}

.stat-card {
  border-radius: 8px;
}

.stat-card :deep(.el-card__body) {
  padding: 12px 14px;
  overflow: hidden;
}

.stat-inner {
  display: flex;
  align-items: center;
  gap: 10px;
}

.stat-icon {
  display: flex;
  align-items: center;
  justify-content: center;
  width: 36px;
  height: 36px;
  flex-shrink: 0;
  border-radius: 9px;
}

.stat-text {
  min-width: 0;
}

.stat-label {
  margin: 0 0 2px;
  font-size: 12px;
  color: #7d8694;
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}

.stat-value {
  margin: 0;
  font-size: 22px;
  font-weight: 600;
  color: var(--admin-heading);
  line-height: 1.2;
}

.stat-sub {
  margin: 3px 0 0;
  font-size: 11px;
  color: #a8a294;
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}

.chart-row {
  display: grid;
  grid-template-columns: minmax(0, 1fr);
  gap: 16px;
  flex: 1;
  min-height: 240px;
}

.chart-card {
  display: flex;
  flex-direction: column;
  min-height: 0;
}

.chart-card :deep(.el-card__header) {
  padding: 12px 16px;
}

.chart-card :deep(.el-card__body) {
  flex: 1;
  min-height: 0;
  display: flex;
  flex-direction: column;
  padding: 10px 16px 8px;
}

.card-head {
  display: flex;
  align-items: baseline;
  gap: 10px;
  flex-wrap: wrap;
}

.chart {
  flex: 1;
  width: 100%;
  min-height: 0;
}

.chart-empty {
  display: flex;
  flex: 1;
  align-items: center;
  justify-content: center;
  font-size: 13px;
  color: #a8a294;
}

/* 快捷入口：四张独立卡，与上面图表卡同底色同边框 */
.shortcut-row {
  display: grid;
  grid-template-columns: repeat(4, minmax(0, 1fr));
  gap: 16px;
  flex-shrink: 0;
}

.shortcut-card {
  border-radius: 8px;
  cursor: pointer;
  transition: border-color 0.2s, background-color 0.2s, transform 0.2s;
}

.shortcut-card :deep(.el-card__body) {
  display: flex;
  align-items: center;
  gap: 12px;
  padding: 16px;
  overflow: hidden;
}

.shortcut-card:hover {
  border-color: var(--el-color-primary-light-7);
  background-color: #f7f3e9;
  transform: translateY(-1px);
}

/* 中等宽度先退到两列，避免卡片挤成两行字 */
@media (max-width: 1400px) {
  .stat-row {
    grid-template-columns: repeat(2, minmax(0, 1fr));
  }
}

/* 窄屏（笔记本分屏、平板）才允许整页滚动，图表给回固定高度 */
@media (max-width: 992px) {
  .page {
    height: auto;
  }

  .stat-row {
    grid-template-columns: repeat(2, minmax(0, 1fr));
  }

  .chart-row {
    flex: none;
  }

  .chart,
  .chart-empty {
    flex: none;
    height: 280px;
  }
}

@media (max-width: 768px) {
  .stat-row {
    grid-template-columns: minmax(0, 1fr);
  }

  .shortcut-row {
    grid-template-columns: repeat(2, minmax(0, 1fr));
  }
}

.shortcut-text {
  min-width: 0;
}

.shortcut-icon {
  display: flex;
  align-items: center;
  justify-content: center;
  width: 32px;
  height: 32px;
  flex-shrink: 0;
  border-radius: 8px;
  color: var(--el-color-primary);
  background-color: #e9ecf0;
}

.shortcut-title {
  margin: 0 0 2px;
  font-size: 14px;
  color: var(--admin-heading);
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}

.shortcut-desc {
  margin: 0;
  font-size: 12px;
  color: #8a8274;
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}
</style>