import i18n from '../i18n'

export function formatPrice(value) {
  return '¥' + Number(value ?? 0).toFixed(2)
}

export function formatTime(value) {
  return value ? String(value).replace('T', ' ') : '-'
}

export const ORDER_STATUSES = [
  'PENDING_PAYMENT',
  'PENDING_SHIPMENT',
  'SHIPPED',
  'COMPLETED',
  'CANCELLED'
]

const STATUS_TAG_TYPES = {
  PENDING_PAYMENT: 'warning',
  PENDING_SHIPMENT: 'primary',
  SHIPPED: 'info',
  COMPLETED: 'success',
  CANCELLED: 'danger'
}

export function orderStatusLabel(status) {
  return ORDER_STATUSES.includes(status) ? i18n.global.t(`status.${status}`) : status
}

export function orderStatusType(status) {
  return STATUS_TAG_TYPES[status] ?? ''
}
