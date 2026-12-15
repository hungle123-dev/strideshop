/**
 * Chỗ duy nhất format ngày giờ. API trả giờ UTC; shop bán ở Việt Nam nên luôn hiện giờ Việt Nam, máy
 * khách đặt múi giờ nào cũng thấy cùng một giờ.
 */
const dateTime = new Intl.DateTimeFormat('vi-VN', {
  timeZone: 'Asia/Ho_Chi_Minh',
  day: '2-digit',
  month: '2-digit',
  year: 'numeric',
  hour: '2-digit',
  minute: '2-digit',
  hourCycle: 'h23',
});

/** `2026-12-12T10:05:00Z` → `12/12/2026 17:05`. */
export function formatDateTime(instant: string): string {
  const part = Object.fromEntries(
    dateTime.formatToParts(new Date(instant)).map(({ type, value }) => [type, value]),
  );
  return `${part.day}/${part.month}/${part.year} ${part.hour}:${part.minute}`;
}
