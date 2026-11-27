/** 格式化为：2026年11月12日 16:30 */
export function formatDateTime(value?: string | Date | null): string {
  if (!value) return '暂无'
  const date = value instanceof Date ? value : new Date(value)
  if (Number.isNaN(date.getTime())) return '暂无'
  const y = date.getFullYear()
  const m = date.getMonth() + 1
  const d = date.getDate()
  const hh = String(date.getHours()).padStart(2, '0')
  const mm = String(date.getMinutes()).padStart(2, '0')
  return `${y}年${m}月${d}日 ${hh}:${mm}`
}

export function displayCategoryName(name?: string | null): string {
  if (!name || !String(name).trim()) return '未分类'
  return String(name).trim()
}
