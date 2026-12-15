import { render, screen } from '@testing-library/react';
import { FormProvider, useForm } from 'react-hook-form';
import { describe, expect, it } from 'vitest';
import { PaymentStep } from '../components/payment-step';
import { emptyCheckout, type CheckoutValues } from '../lib/checkout-schema';

function Step({ stripeKey }: { stripeKey: string | null }) {
  const form = useForm<CheckoutValues>({ defaultValues: emptyCheckout });
  return (
    <FormProvider {...form}>
      <PaymentStep stripeKey={stripeKey} onEditAddress={() => {}} />
    </FormProvider>
  );
}

describe('PaymentStep: chọn thẻ (WEB-11)', () => {
  it('có publishable key: chọn được thẻ, báo nhập thẻ ở bước sau', () => {
    render(<Step stripeKey="pk_test_123" />);

    expect(screen.getByRole('radio', { name: /Thẻ tín dụng/ })).toBeEnabled();
    expect(screen.getByText(/Nhập thẻ ở bước sau/)).toBeInTheDocument();
  });

  it('thiếu key: khóa thẻ, báo chưa cấu hình; COD vẫn chọn được', () => {
    render(<Step stripeKey={null} />);

    expect(screen.getByRole('radio', { name: /Thẻ tín dụng/ })).toBeDisabled();
    expect(screen.getByText('Chưa cấu hình thanh toán thẻ.')).toBeInTheDocument();
    expect(screen.getByRole('radio', { name: /COD/ })).toBeEnabled();
  });
});
