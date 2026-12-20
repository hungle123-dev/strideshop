import { render, screen } from '@testing-library/react';
import { expect, it } from 'vitest';
import { HomeHero } from '../components/home-hero';
import { SportEntries } from '../components/sport-entries';

it('giữ hai lối mua hàng và sáu danh mục khi đổi ảnh', () => {
  render(
    <>
      <HomeHero />
      <SportEntries />
    </>,
  );
  expect(screen.getByRole('link', { name: 'Xem hàng mới' })).toHaveAttribute(
    'href',
    '#new-arrivals',
  );
  expect(screen.getByRole('link', { name: 'Mua giày chạy bộ' }).getAttribute('href')).toContain(
    'men-shoes-running',
  );
  expect(screen.getAllByRole('link')).toHaveLength(8);
});
