import { screen } from '@testing-library/react';
import { renderWithQueryClient } from '@tests/render';
import { WishlistProvider } from '@/features/cart';
import { describe, expect, it } from 'vitest';
import { ProductCard } from '../components/product-card';
import type { ProductCardData } from '../lib/types';

const nbsp = (s: string | null) => s?.replace(/ /g, ' ');

const render = (card: React.ReactNode) =>
  renderWithQueryClient(<WishlistProvider>{card}</WishlistProvider>);

function card(overrides: Partial<ProductCardData> = {}): ProductCardData {
  return {
    colorwayCode: 'SX000120',
    productSlug: 'aero-runner-100',
    name: 'Aero Runner 100',
    line: 'PERFORMANCE',
    gender: 'MEN',
    imageUrl: '/seed-img/shoe/black/SX000120/1.svg',
    hoverImageUrl: '/seed-img/shoe/black/SX000120/2.svg',
    price: { list: { amount: 2_500_000, currency: 'VND' }, sale: null, discountPercent: null },
    colorCount: 3,
    badges: ['NEW'],
    rating: { average: 4.5, count: 10 },
    soldOut: false,
    ...overrides,
  };
}

describe('ProductCard', () => {
  it('không sale: một giá, link tới PDP, số màu, badge', () => {
    render(<ProductCard card={card()} />);

    expect(screen.getByRole('link', { name: 'Aero Runner 100' })).toHaveAttribute(
      'href',
      '/products/aero-runner-100/SX000120',
    );
    expect(nbsp(screen.getByText(/2\.500\.000/).textContent)).toBe('2.500.000 ₫');
    expect(screen.queryByText(/%/)).not.toBeInTheDocument();
    expect(screen.getByText('Performance · 3 màu')).toBeInTheDocument();
    expect(screen.getByText('Mới')).toBeInTheDocument();
    expect(screen.queryByText('Hết hàng')).not.toBeInTheDocument();
  });

  it('có sale: giá sale, giá gốc gạch, % giảm', () => {
    render(
      <ProductCard
        card={card({
          price: {
            list: { amount: 2_500_000, currency: 'VND' },
            sale: { amount: 2_000_000, currency: 'VND' },
            discountPercent: 20,
          },
        })}
      />,
    );

    expect(nbsp(screen.getByText(/2\.000\.000/).textContent)).toBe('2.000.000 ₫');
    expect(screen.getByText(/2\.500\.000/).closest('s')).not.toBeNull();
    expect(screen.getByText('-20%')).toBeInTheDocument();
  });

  it('hết hàng, một màu, không có ảnh 2', () => {
    render(<ProductCard card={card({ soldOut: true, colorCount: 1, hoverImageUrl: null })} />);

    expect(screen.getByText('Hết hàng')).toBeInTheDocument();
    expect(screen.getByText('Performance')).toBeInTheDocument();
    expect(document.querySelectorAll('img')).toHaveLength(1);
  });

  it('dòng OTHER không hiện nhãn', () => {
    render(<ProductCard card={card({ line: 'OTHER' })} />);

    expect(screen.getByText('3 màu')).toBeInTheDocument();
  });
});
