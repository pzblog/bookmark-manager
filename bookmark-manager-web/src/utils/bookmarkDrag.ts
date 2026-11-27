/** 组内拖拽会话：dragover 阶段读不到 dataTransfer，用内存态传递 */

export type BookmarkDragSession = {
  groupKey: string
  websiteId: number
}

let session: BookmarkDragSession | null = null

export function beginBookmarkDrag(next: BookmarkDragSession) {
  session = next
}

export function getBookmarkDrag() {
  return session
}

export function endBookmarkDrag() {
  session = null
}
