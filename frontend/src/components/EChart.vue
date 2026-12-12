<script setup>
import { onBeforeUnmount, onMounted, ref, watch } from 'vue'
import * as echarts from 'echarts'

const props = defineProps({
  option: { type: Object, required: true },
  height: { type: String, default: '300px' }
})

const el = ref(null)
let chart = null
let observer = null

function resize() {
  if (chart) {
    chart.resize()
  }
}

onMounted(() => {
  chart = echarts.init(el.value)
  chart.setOption(props.option)

  // 页签切换、窗口缩放时容器尺寸会变，用 ResizeObserver 自动重绘
  if (typeof ResizeObserver !== 'undefined') {
    observer = new ResizeObserver(resize)
    observer.observe(el.value)
  }
  window.addEventListener('resize', resize)
})

watch(
  () => props.option,
  (value) => {
    if (chart) {
      chart.setOption(value, true)
    }
  },
  { deep: true }
)

onBeforeUnmount(() => {
  window.removeEventListener('resize', resize)
  if (observer) {
    observer.disconnect()
    observer = null
  }
  if (chart) {
    chart.dispose()
    chart = null
  }
})
</script>

<template>
  <div ref="el" class="echart" :style="{ height }"></div>
</template>
