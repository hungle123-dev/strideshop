import { expect, it } from 'vitest';
import { formatDateTime } from '../date';

it('đổi giờ UTC của API sang giờ Việt Nam, kể cả khi sang ngày mới', () => {
  expect(formatDateTime('2026-12-12T10:05:00Z')).toBe('12/12/2026 17:05');
  expect(formatDateTime('2026-12-31T17:00:00.123Z')).toBe('01/01/2027 00:00');
});
