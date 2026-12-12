// 0 待社团初审 → 1 待团委审批 → 2 已通过
// 3 社团退回 / 4 团委驳回 / 5 已撤回：学生可修改后重新提交
export const STATUS_OPTIONS = [
  { value: 0, label: '待社团初审', type: 'warning' },
  { value: 1, label: '待团委审批', type: 'primary' },
  { value: 2, label: '已通过', type: 'success' },
  { value: 3, label: '社团退回', type: 'danger' },
  { value: 4, label: '团委驳回', type: 'danger' },
  { value: 5, label: '已撤回', type: 'info' }
]

const STATUS_MAP = new Map(STATUS_OPTIONS.map((item) => [item.value, item]))

export function statusMeta(code) {
  return STATUS_MAP.get(Number(code)) || { label: '未知', type: 'info' }
}

/** 被退回或已撤回的申请，学生可以改内容重新提交 */
export function canEdit(code) {
  return [3, 4, 5].includes(Number(code))
}

/** 审批中的申请，学生可以撤回 */
export function canWithdraw(code) {
  return [0, 1].includes(Number(code))
}

// 公示异议：0 待处理、1 成立、2 不成立
export const OBJECTION_STATUS_OPTIONS = [
  { value: 0, label: '待处理', type: 'warning' },
  { value: 1, label: '异议成立', type: 'danger' },
  { value: 2, label: '异议不成立', type: 'info' }
]

const OBJECTION_STATUS_MAP = new Map(OBJECTION_STATUS_OPTIONS.map((item) => [item.value, item]))

export function objectionStatusMeta(code) {
  return OBJECTION_STATUS_MAP.get(Number(code)) || { label: '未知', type: 'info' }
}

// 申请历史留痕的动作文案
export const HISTORY_ACTION_LABELS = {
  SUBMIT: '提交申请',
  RESUBMIT: '修改后重新提交',
  WITHDRAW: '撤回申请',
  CLUB_APPROVE: '社团初审通过',
  CLUB_REJECT: '社团退回',
  TEACHER_APPROVE: '团委审批通过',
  TEACHER_REJECT: '团委驳回',
  OBJECTION_ACCEPT: '公示异议成立，申请被打回'
}

export function historyActionLabel(action) {
  return HISTORY_ACTION_LABELS[action] || action || '未知操作'
}
