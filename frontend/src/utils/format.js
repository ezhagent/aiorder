export function formatPrice(value) {
  return '¥' + Number(value ?? 0).toFixed(2)
}

export function formatTime(value) {
  return value ? String(value).replace('T', ' ') : '-'
}

export const ORDER_STATUS = {
  PENDING_PAYMENT: { label: 'Pending payment', type: 'warning' },
  PENDING_SHIPMENT: { label: 'Pending shipment', type: 'primary' },
  SHIPPED: { label: 'Shipped', type: 'info' },
  COMPLETED: { label: 'Completed', type: 'success' },
  CANCELLED: { label: 'Cancelled', type: 'danger' }
}

export function orderStatusLabel(status) {
  return ORDER_STATUS[status]?.label ?? status
}

export function orderStatusType(status) {
  return ORDER_STATUS[status]?.type ?? ''
}
