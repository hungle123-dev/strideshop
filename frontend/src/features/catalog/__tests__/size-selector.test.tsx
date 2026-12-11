import { render, screen } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { describe, expect, it, vi } from 'vitest';
import { SizeSelector } from '../components/size-selector';
import type { ProductSize } from '../lib/types';

const sizes: ProductSize[] = [
  { skuId: 'a', label: '40', availability: 'IN_STOCK' },
  { skuId: 'b', label: '41', availability: 'OUT' },
  { skuId: 'c', label: '42', availability: 'IN_STOCK' },
];

describe('SizeSelector', () => {
  it('size hết hàng bị gạch, aria-disabled, bấm không chọn được', async () => {
    const onChange = vi.fn();
    render(<SizeSelector sizes={sizes} value={null} onChange={onChange} />);

    const out = screen.getByRole('radio', { name: '41, hết hàng' });
    expect(out).toHaveAttribute('aria-disabled', 'true');
    expect(out).toHaveClass('line-through');

    await userEvent.click(out);
    expect(onChange).not.toHaveBeenCalled();

    await userEvent.click(screen.getByRole('radio', { name: '42' }));
    expect(onChange).toHaveBeenCalledWith('c');
  });

  it('mũi tên bỏ qua size hết hàng', async () => {
    const onChange = vi.fn();
    render(<SizeSelector sizes={sizes} value="a" onChange={onChange} />);

    await userEvent.tab();
    expect(screen.getByRole('radio', { name: '40' })).toHaveFocus();
    await userEvent.keyboard('{ArrowRight}');

    expect(onChange).toHaveBeenCalledWith('c');
    expect(screen.getByRole('radio', { name: '42' })).toHaveFocus();
  });

  it('chưa chọn size mà đã bấm thêm vào giỏ thì báo lỗi', () => {
    render(<SizeSelector sizes={sizes} value={null} onChange={() => {}} invalid />);

    expect(screen.getByRole('alert')).toHaveTextContent('Vui lòng chọn size');
    expect(screen.getByRole('radiogroup')).toHaveAttribute('aria-invalid', 'true');
  });

  it('còn ít size thì nhắc', () => {
    render(<SizeSelector sizes={sizes} value={null} onChange={() => {}} />);
    expect(screen.getByText('Chỉ còn vài size')).toBeInTheDocument();
  });
});
