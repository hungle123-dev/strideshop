/** Tải lại toàn bộ trang, bỏ mọi thứ đang có trong bộ nhớ. Tách riêng để test thay được. */
export function reloadAt(path: string): void {
  window.location.assign(path);
}

export function reload(): void {
  window.location.reload();
}
