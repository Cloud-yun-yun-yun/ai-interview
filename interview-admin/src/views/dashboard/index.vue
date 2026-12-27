<script setup lang="ts">
import { computed, nextTick, onBeforeUnmount, onMounted, ref } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import * as echarts from 'echarts/core'
import { BarChart, PieChart } from 'echarts/charts'
import { GridComponent, LegendComponent, TooltipComponent } from 'echarts/components'
import { CanvasRenderer } from 'echarts/renderers'
import { getDashboardStats, type DashboardStats } from '@/api/admin'

/** 按需引入：柱状图 + 饼图 + 坐标轴/提示框/图例，避免把整个 echarts 打进包里 */
echarts.use([BarChart, PieChart, GridComponent, TooltipComponent, LegendComponent, CanvasRenderer])

const router = useRouter()

const loading = ref(false)
const stats = ref<DashboardStats | null>(null)

/** 五个数字卡：可用码 → 待发码 → 待面试 → 进行中 → 已完成，正好是一条链路 */
const statCards = computed(() => {
  const s = stats.value
  return [
    {
      label: '可用邀请码',
      value: s?.availableCodes ?? 0,
      sub: '启用未过期、未分配',
      icon: 'Ticket',
      color: '#1e4266',
      bg: '#e6ebef',
    },
    {
      label: '待发码',
      value: s?.pendingInvite ?? 0,
      sub: '已建约面，未发邀请码',
      icon: 'AlarmClock',
      color: '#a8762a',
      bg: '#f7ecd9',
    },
    {
      label: '待面试',
      value: s?.awaitingExam ?? 0,
      sub: '码已发，等人进考场',
      icon: 'Calendar',
      color: '#2f5b86',
      bg: '#e4ebf2',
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

const schedule = computed(() => stats.value?.schedule ?? [])
const scheduleTotal = computed(() => schedule.value.reduce((sum, d) => sum + d.count, 0))
const busiest = computed(() => {
  const max = schedule.value.reduce((m, d) => Math.max(m, d.count), 0)
  if (!max) return ''
  const day = schedule.value.find((d) => d.count === max)
  return day ? `${day.label} ${day.weekday}（${max} 人）` : ''
})

const recordStatus = computed(() => stats.value?.recordStatus)
const recordTotal = computed(() => {
  const r = recordStatus.value
  return r ? r.finished + r.inProgress + r.aborted + r.notStarted : 0
})

const shortcuts = [
  { title: '约面管理', desc: '安排候选人面试', icon: 'AlarmClock', path: '/interview/appointment' },
  { title: '面试记录', desc: '看谁考完、考了多久', icon: 'Tickets', path: '/interview/record' },
  { title: 'AI 考试配置', desc: '配置方向/音色/时长', icon: 'Setting', path: '/ai/exam-config' },
  { title: '邀请码', desc: '生成与分配邀请码', icon: 'Ticket', path: '/invite-code' },
]

const scheduleEl = ref<HTMLElement>()
const statusEl = ref<HTMLElement>()
let scheduleChart: echarts.ECharts | null = null
let statusChart: echarts.ECharts | null = null
let observer: ResizeObserver | null = null

onMounted(async () => {
  await load()
  await nextTick()
  initCharts()
  observer = new ResizeObserver(() => {
    scheduleChart?.resize()
    statusChart?.resize()
  })
  ;[scheduleEl, statusEl].forEach((el) => {
    if (el.value) observer?.observe(el.value)
  })
})

onBeforeUnmount(() => {
  observer?.disconnect()
  scheduleChart?.dispose()
  statusChart?.dispose()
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

function initCharts() {
  // 没数据的图是 v-show 隐藏的，容器尺寸为 0，先别 init
  if (scheduleEl.value && scheduleTotal.value) {
    scheduleChart = echarts.init(scheduleEl.value)
    scheduleChart.setOption(buildScheduleOption())
  }
  if (statusEl.value && recordTotal.value) {
    statusChart = echarts.init(statusEl.value)
    statusChart.setOption(buildStatusOption())
  }
}

/** 排期柱状图：看哪天堆了几个人；>=3 人标琥珀色提醒错开 */
function buildScheduleOption() {
  const today = schedule.value[0]?.date
  const days = schedule.value
  return {
    grid: { left: 8, right: 12, top: 26, bottom: 4, containLabel: true },
    tooltip: {
      trigger: 'axis',
      axisPointer: { type: 'shadow' },
      formatter: (params: any) => {
        const p = Array.isArray(params) ? params[0] : params
        const day = days[p.dataIndex]
        if (!day) return ''
        const who = day.names.length ? `<br/>${day.names.join('<br/>')}` : '<br/>这天没人约'
        return `${day.date} ${day.weekday}<br/><b>${day.count}</b> 人${who}`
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
        lineHeight: 15,
        // 横轴只标“日”，没人约的日子不标字；今天和有人约的日子再补一行星期
        formatter: (value: string, index: number) => {
          const day = days[index]
          if (!day) return value
          if (!day.count && index !== 0) return ''
          const dayOfMonth = day.date.slice(8)
          // 跨月那天写成「1/1」，不然 27…09 连起来会读错月份
          const head = dayOfMonth === '01' ? `${Number(day.date.slice(5, 7))}/1` : dayOfMonth
          return `${head}\n${day.weekday}`
        },
      },
    },
    yAxis: {
      type: 'value',
      minInterval: 1,
      splitLine: { lineStyle: { color: '#efe9db' } },
      axisLabel: { color: '#8a8274', fontSize: 12 },
    },
    series: [
      {
        type: 'bar',
        barMaxWidth: 26,
        data: days.map((d) => ({
          value: d.count,
          itemStyle: {
            borderRadius: [4, 4, 0, 0],
            color: d.date === today ? '#1e4266' : d.count >= 3 ? '#a8762a' : '#8fa9c0',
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
    ],
  }
}

/** 记录状态：环形图看“考完 / 在考 / 断了 / 还没开考”各多少条 */
function buildStatusOption() {
  const r = recordStatus.value
  const data = [
    { name: '已完成', value: r?.finished ?? 0, itemStyle: { color: '#4a7a4e' } },
    { name: '进行中', value: r?.inProgress ?? 0, itemStyle: { color: '#2f5b86' } },
    { name: '中断', value: r?.aborted ?? 0, itemStyle: { color: '#a8762a' } },
    { name: '未开始', value: r?.notStarted ?? 0, itemStyle: { color: '#d9d2c2' } },
  ]
  return {
    tooltip: { trigger: 'item', formatter: '{b}：{c} 条（{d}%）' },
    legend: {
      bottom: 0,
      left: 'center',
      itemWidth: 9,
      itemHeight: 9,
      textStyle: { color: '#7d8694', fontSize: 12 },
    },
    series: [
      {
        type: 'pie',
        radius: ['52%', '74%'],
        center: ['50%', '44%'],
        avoidLabelOverlap: true,
        label: { show: false },
        labelLine: { show: false },
        emphasis: { scale: true, scaleSize: 4 },
        data,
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
    <!-- 五个数字卡：一条链路走到底 -->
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

    <!-- 图表区：占满剩余高度，随窗口伸缩 -->
    <div class="chart-row">
      <el-card shadow="never" class="page-card chart-card">
        <template #header>
          <div class="card-head">
            <span class="table-title">未来 14 天面试安排</span>
            <span class="card-tip">
              共 {{ scheduleTotal }} 场<template v-if="busiest">，最挤的是 {{ busiest }}</template>
            </span>
          </div>
        </template>
        <div v-show="scheduleTotal" ref="scheduleEl" class="chart"></div>
        <div v-if="!scheduleTotal" class="chart-empty">
          未来两周还没有安排面试，去「约面管理」把时间定下来
        </div>
      </el-card>

      <el-card shadow="never" class="page-card chart-card">
        <template #header>
          <div class="card-head">
            <span class="table-title">面试记录状态</span>
            <span class="card-tip">共 {{ recordTotal }} 条</span>
          </div>
        </template>
        <div v-show="recordTotal" ref="statusEl" class="chart"></div>
        <div v-if="!recordTotal" class="chart-empty">还没有面试记录</div>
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
  grid-template-columns: repeat(5, minmax(0, 1fr));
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
  grid-template-columns: minmax(0, 2fr) minmax(0, 1fr);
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
  padding: 10px 12px 6px;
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

/* 中等宽度先退到三列，避免五个卡挤成两行字 */
@media (max-width: 1400px) {
  .stat-row {
    grid-template-columns: repeat(3, minmax(0, 1fr));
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
    grid-template-columns: minmax(0, 1fr);
    flex: none;
  }

  .chart,
  .chart-empty {
    flex: none;
    height: 260px;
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









