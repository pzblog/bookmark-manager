const DEFAULT_FAVICON = '/default-favicon.svg'

export function resolveFaviconUrl(url?: string | null): string {
  if (!url || !url.trim()) {
    return DEFAULT_FAVICON
  }
  return url
}

export function onFaviconError(event: Event): void {
  const img = event.target as HTMLImageElement
  if (img.dataset.fallbackApplied === '1') {
    return
  }
  img.dataset.fallbackApplied = '1'
  img.src = DEFAULT_FAVICON
}

export { DEFAULT_FAVICON }
