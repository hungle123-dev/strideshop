import { expect, it } from 'vitest';
import { onePerProduct } from '../lib/one-per-product';

it('mỗi mẫu giữ màu đầu tiên, theo đúng thứ tự cũ', () => {
  const card = (productSlug: string, colorwayCode: string) => ({ productSlug, colorwayCode });
  expect(
    onePerProduct([card('zen', 'Z0'), card('zen', 'Z1'), card('aero', 'A0'), card('zen', 'Z2')]),
  ).toEqual([card('zen', 'Z0'), card('aero', 'A0')]);
});
