<script setup>
import { ref, watch } from 'vue'
import api from '../api'
import { roleLabel } from '../auth'
import { historyActionLabel, statusMeta } from '../status'

const props = defineProps({
  modelValue: { type: Boolean, default: false },
  application: { type: Object, default: null }
})

const emit = defineEmits(['update:modelValue'])

const list = ref([])
const loading = ref(false)

watch(
  () => props.modelValue,
  async (open) => {
    if (!open || !props.application) return
    loading.value = true
    try {
      list.value = (await api.get(`/applications/${props.application.id}/history`)) || []
    } catch {
      list.value = []
    } finally {
      loading.value = false
    }
  }
)

function close(value) {
  emit('update:modelValue', value)
}

function timelineType(action) {
  if (action === 'CLUB_REJECT' || action === 'TEACHER_REJECT' || action === 'OBJECTION_ACCEPT') {
    return 'danger'
  }
  if (action === 'CLUB_APPROVE' || action === 'TEACHER_APPROVE') {
    return 'success'
  }
  if (action === 'WITHDRAW') {
    return 'info'
  }
  return 'primary'
}
</script>

<template>
  <el-dialog
    :model-value="modelValue"
    :title="application ? `审批记录 · ${application.activityName}` : '审批记录'"
    width="560px"
    @update:model-value="close"
  >
    <div v-loading="loading" class="history-body">
      <el-timeline v-if="list.length">
        <el-timeline-item
          v-for="item in list"
          :key="item.id"
          :timestamp="item.createdAt"
          :type="timelineType(item.action)"
          placement="top"
        >
          <p class="history-action">
            {{ historyActionLabel(item.action) }}
            <span class="muted">→ {{ statusMeta(item.toStatus).label }}</span>
          </p>
          <p class="history-meta">
            操作人：{{ item.operatorName || '—' }}
            <template v-if="item.operatorRole">（{{ roleLabel(item.operatorRole) }}）</template>
          </p>
          <p v-if="item.note" class="history-note">{{ item.note }}</p>
        </el-timeline-item>
      </el-timeline>
      <el-empty v-else-if="!loading" description="暂无审批记录" />
    </div>
  </el-dialog>
</template>
