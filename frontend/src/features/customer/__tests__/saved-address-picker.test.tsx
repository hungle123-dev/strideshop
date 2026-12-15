import { screen, waitFor } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { FormProvider, useForm, useWatch } from 'react-hook-form';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import * as session from '@/shared/lib/session';
import { emptyAddress } from '@/shared/lib/address-fields';
import { renderWithQueryClient } from '@tests/render';
import { SavedAddressPicker } from '../components/saved-address-picker';

const address = (id: string, fullName: string, line1: string, isDefault: boolean) => ({
  id,
  fullName,
  phone: '0901234567',
  line1,
  line2: '',
  ward: '',
  district: '',
  province: 'HCM',
  isDefault,
});
const addresses = [
  address('a1', 'An', '1 Le Loi', true),
  address('a2', 'Binh', '9 Hai Ba Trung', false),
];

/** Form tối giản có các ô địa chỉ như form checkout, in giá trị ra để kiểm. */
function Form({ initial = emptyAddress }: { initial?: typeof emptyAddress }) {
  const form = useForm({ defaultValues: initial });
  const [fullName, line1] = useWatch({ control: form.control, name: ['fullName', 'line1'] });
  return (
    <FormProvider {...form}>
      <SavedAddressPicker />
      <output data-testid="values">{`${fullName}|${line1}`}</output>
    </FormProvider>
  );
}

function signedIn(signed: boolean) {
  vi.spyOn(session, 'sessionState').mockReturnValue(
    signed
      ? { status: 'signed-in', account: { id: 'an', email: 'an@example.com', role: 'CUSTOMER' } }
      : { status: 'guest' },
  );
  vi.spyOn(session, 'subscribeSession').mockReturnValue(() => {});
  vi.spyOn(session, 'currentToken').mockResolvedValue(null);
}

describe('Chọn địa chỉ đã lưu ở checkout (CUS-01)', () => {
  let fetchMock: ReturnType<typeof vi.fn>;

  beforeEach(() => {
    fetchMock = vi.fn(async () => Response.json({ data: { addresses, maxAddresses: 10 } }));
    vi.stubGlobal('fetch', fetchMock);
  });
  afterEach(() => {
    vi.unstubAllGlobals();
    vi.restoreAllMocks();
  });

  it('điền sẵn địa chỉ mặc định khi các ô còn trống, chọn địa chỉ khác thì điền lại', async () => {
    signedIn(true);
    renderWithQueryClient(<Form />);

    await waitFor(() => expect(screen.getByTestId('values')).toHaveTextContent('An|1 Le Loi'));
    expect(screen.getByLabelText('Địa chỉ đã lưu')).toHaveValue('a1');

    await userEvent.selectOptions(screen.getByLabelText('Địa chỉ đã lưu'), 'a2');
    expect(screen.getByTestId('values')).toHaveTextContent('Binh|9 Hai Ba Trung');
  });

  it('khách đã gõ địa chỉ thì không ghi đè', async () => {
    signedIn(true);
    renderWithQueryClient(<Form initial={{ ...emptyAddress, fullName: 'Chi' }} />);

    expect(await screen.findByLabelText('Địa chỉ đã lưu')).toHaveValue('');
    expect(screen.getByTestId('values')).toHaveTextContent('Chi|');
  });

  it('khách vãng lai: không hỏi sổ địa chỉ, không hiện gì', () => {
    signedIn(false);
    renderWithQueryClient(<Form />);

    expect(screen.queryByLabelText('Địa chỉ đã lưu')).not.toBeInTheDocument();
    expect(fetchMock).not.toHaveBeenCalled();
  });
});
