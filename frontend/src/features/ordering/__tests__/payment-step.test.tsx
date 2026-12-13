import { render, screen } from '@testing-library/react';
import { FormProvider, useForm } from 'react-hook-form';
import { afterEach, describe, expect, it, vi } from 'vitest';
import { PaymentStep } from '../components/payment-step';
import { emptyCheckout, type CheckoutValues } from '../lib/checkout-schema';

function Step() {
  const form = useForm<CheckoutValues>({ defaultValues: emptyCheckout });
  return (
    <FormProvider {...form}>
      <PaymentStep onEditAddress={() => {}} />
    </FormProvider>
  );
}

describe('PaymentStep: chọn thẻ (WEB-11)', () => {
  afterEach(() => vi.unstubAllEnvs());

  it('có publishable key: chọn được thẻ, báo nhập thẻ ở bước sau', () => {
    vi.stubEnv('NEXT_PUBLIC_STRIPE_PUBLISHABLE_KEY', 'pk_test_123');
    render(<Step />);

    expect(screen.getByRole('radio', { name: /Thẻ tín dụng/ })).toBeEnabled();
    expect(screen.getByText(/Nhập thẻ ở bước sau/)).toBeInTheDocument();
  });

  it('thiếu key: khóa thẻ, báo chưa cấu hình; COD vẫn chọn được', () => {
    vi.stubEnv('NEXT_PUBLIC_STRIPE_PUBLISHABLE_KEY', ' ');
    render(<Step />);

    expect(screen.getByRole('radio', { name: /Thẻ tín dụng/ })).toBeDisabled();
    expect(screen.getByText('Chưa cấu hình thanh toán thẻ.')).toBeInTheDocument();
    expect(screen.getByRole('radio', { name: /COD/ })).toBeEnabled();
  });
});
