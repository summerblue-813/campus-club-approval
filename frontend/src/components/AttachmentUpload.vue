<script setup>
import { computed, ref } from 'vue'
import { ElMessage } from 'element-plus'
import api from '../api'

const props = defineProps({
  modelValue: { type: String, default: '' }
})

const emit = defineEmits(['update:modelValue'])

const ALLOWED_EXTENSIONS = ['pdf', 'jpg', 'jpeg', 'png', 'webp']
const MAX_SIZE = 10 * 1024 * 1024

const uploading = ref(false)

const hasAttachment = computed(() => Boolean(props.modelValue))

const attachmentLabel = computed(() => {
  if (!props.modelValue) return ''
  const name = String(props.modelValue).split('/').pop() || ''
  const dot = name.lastIndexOf('.')
  return dot >= 0 ? `附件${name.slice(dot).toUpperCase()}` : '附件'
})

function beforeUpload(file) {
  const extension = (file.name.split('.').pop() || '').toLowerCase()
  if (!ALLOWED_EXTENSIONS.includes(extension)) {
    ElMessage.warning('附件只支持 PDF / JPG / JPEG / PNG / WEBP')
    return false
  }
  if (file.size > MAX_SIZE) {
    ElMessage.warning('附件不能超过 10MB')
    return false
  }
  return true
}

async function upload(options) {
  const data = new FormData()
  data.append('file', options.file)

  uploading.value = true
  try {
    const result = await api.post('/applications/attachment', data)
    emit('update:modelValue', result.path)
    ElMessage.success('附件上传成功')
    options.onSuccess(result)
  } catch (error) {
    options.onError(error)
  } finally {
    uploading.value = false
  }
}

function clear() {
  emit('update:modelValue', '')
}
</script>

<template>
  <div class="attachment-upload">
    <div class="attachment-actions">
      <el-upload
        :show-file-list="false"
        :before-upload="beforeUpload"
        :http-request="upload"
        :disabled="uploading"
        accept=".pdf,.jpg,.jpeg,.png,.webp"
      >
        <el-button size="small" :loading="uploading">
          {{ hasAttachment ? '重新上传' : '选择附件' }}
        </el-button>
      </el-upload>
      <template v-if="hasAttachment">
        <span class="attachment-name">{{ attachmentLabel }}</span>
        <el-button link type="danger" size="small" @click="clear">移除</el-button>
      </template>
    </div>
    <p class="attachment-tip">支持 PDF / JPG / JPEG / PNG / WEBP，单个文件不超过 10MB，可不传</p>
  </div>
</template>
