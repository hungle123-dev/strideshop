import { describe, expect, it } from 'vitest';
import { parseSeedImageParams, renderSeedImage } from '../lib/seed-image';

describe('parseSeedImageParams', () => {
  it('đọc URL do seed sinh', () => {
    expect(
      parseSeedImageParams({ kind: 'shoe', colors: 'black-white', code: 'SX000120', n: '2.svg' }),
    ).toEqual({ kind: 'shoe', colors: ['black', 'white'], code: 'SX000120', n: 2 });
  });

  it.each([
    { kind: 'hat', colors: 'black', code: 'SX1', n: '1.svg' },
    { kind: 'shoe', colors: 'Black', code: 'SX1', n: '1.svg' },
    { kind: 'shoe', colors: 'black', code: '<script>', n: '1.svg' },
    { kind: 'shoe', colors: 'black', code: 'SX1', n: '1.png' },
    { kind: 'shoe', colors: 'black', code: 'SX1', n: '0.svg' },
  ])('từ chối tham số lạ %o', (raw) => {
    expect(parseSeedImageParams(raw)).toBeNull();
  });
});

describe('renderSeedImage', () => {
  it('tô theo màu colorway, khác màu thì khác ảnh', () => {
    const black = renderSeedImage({ kind: 'shoe', colors: ['black'], code: 'SX1', n: 1 });
    const red = renderSeedImage({ kind: 'shoe', colors: ['red'], code: 'SX1', n: 1 });

    expect(black).toContain('#1c1c1c');
    expect(red).toContain('#d12b2b');
    expect(black).not.toEqual(red);
  });

  it('mỗi ảnh một góc nhìn, áo khác giày', () => {
    const first = renderSeedImage({ kind: 'shoe', colors: ['blue'], code: 'SX1', n: 1 });
    const second = renderSeedImage({ kind: 'shoe', colors: ['blue'], code: 'SX1', n: 2 });
    const tee = renderSeedImage({ kind: 'apparel', colors: ['blue'], code: 'SX1', n: 1 });

    expect(first).not.toEqual(second);
    expect(tee).not.toEqual(first);
    expect(second).toContain('SX1 · 2');
  });

  it('họ màu lạ vẫn ra màu ổn định', () => {
    const a = renderSeedImage({ kind: 'apparel', colors: ['teal'], code: 'SX1', n: 1 });
    expect(a).toEqual(renderSeedImage({ kind: 'apparel', colors: ['teal'], code: 'SX1', n: 1 }));
    expect(a).toContain('hsl(');
  });
});
