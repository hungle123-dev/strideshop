'use client';

import { useState } from 'react';
import { t } from '@/shared/i18n';
import {
  AlertDialog,
  AlertDialogAction,
  AlertDialogCancel,
  AlertDialogContent,
  AlertDialogDescription,
  AlertDialogFooter,
  AlertDialogTitle,
  AlertDialogTrigger,
} from '@/shared/ui/alert-dialog';
import { Button } from '@/shared/ui/button';
import {
  addressErrorCode,
  useAddressBook,
  useRemoveAddress,
  useSaveAddress,
} from '../hooks/use-address-book';
import { addressLine, formValuesOf, makeDefaultRequest } from '../lib/address-schema';
import type { SavedAddress } from '../lib/types';
import { AddressForm } from './address-form';

const a = t.addresses;

/** Đang sửa địa chỉ nào: `'new'` là đang thêm, `null` là không sửa gì. */
type Editing = string | 'new' | null;

/**
 * Trang sổ địa chỉ (CUS-01, FR-ACC-05): xem, thêm, sửa, xóa, đặt mặc định. Tối đa `maxAddresses`
 * địa chỉ (server trả giới hạn, không chép hằng số); địa chỉ mặc định đứng đầu.
 */
export function AddressBookManager() {
  const book = useAddressBook();
  const [editing, setEditing] = useState<Editing>(null);
  const remove = useRemoveAddress();
  const makeDefault = useSaveAddress();

  if (book.isPending) return <p className="text-muted-foreground">{a.loading}</p>;
  if (book.isError) {
    return (
      <div className="space-y-3">
        <p>{a.loadError}</p>
        <Button variant="outline" onClick={() => void book.refetch()}>
          {a.retry}
        </Button>
      </div>
    );
  }

  const { addresses, maxAddresses } = book.data;
  const full = addresses.length >= maxAddresses;
  const busy = remove.isPending || makeDefault.isPending;
  const failed = remove.error ?? makeDefault.error;

  return (
    <div className="space-y-6">
      <div className="flex items-center justify-between gap-4">
        <p className="text-sm text-muted-foreground">{a.count(addresses.length, maxAddresses)}</p>
        {editing !== 'new' && (
          <Button onClick={() => setEditing('new')} disabled={full}>
            {a.add}
          </Button>
        )}
      </div>
      {full && <p className="text-sm text-muted-foreground">{a.full(maxAddresses)}</p>}
      {failed && (
        <p role="alert" className="text-sm text-destructive">
          {a.errors[addressErrorCode(failed)] ?? a.errors.generic}
        </p>
      )}

      {editing === 'new' && (
        <AddressForm canChooseDefault={addresses.length > 0} onDone={() => setEditing(null)} />
      )}

      {addresses.length === 0 && editing !== 'new' && <p>{a.empty}</p>}

      <ul className="space-y-4">
        {addresses.map((address) =>
          editing === address.id ? (
            <li key={address.id}>
              <AddressForm
                id={address.id}
                initial={formValuesOf(address)}
                canChooseDefault
                onDone={() => setEditing(null)}
              />
            </li>
          ) : (
            <li key={address.id} className="space-y-3 rounded-lg border p-4">
              <AddressCard address={address} />
              <div className="flex flex-wrap gap-2">
                <Button
                  size="sm"
                  variant="outline"
                  disabled={busy}
                  onClick={() => setEditing(address.id)}
                  aria-label={a.editLabel(address.fullName)}
                >
                  {a.edit}
                </Button>
                {!address.isDefault && (
                  <Button
                    size="sm"
                    variant="outline"
                    disabled={busy}
                    onClick={() =>
                      makeDefault.mutate({ id: address.id, body: makeDefaultRequest(address) })
                    }
                  >
                    {a.setDefault}
                  </Button>
                )}
                <RemoveAddress
                  address={address}
                  disabled={busy}
                  onConfirm={() => remove.mutate(address.id)}
                />
              </div>
            </li>
          ),
        )}
      </ul>
    </div>
  );
}

function AddressCard({ address }: { address: SavedAddress }) {
  return (
    <div className="space-y-1">
      <p className="font-medium">
        {address.fullName}
        {address.isDefault && (
          <span className="ml-2 rounded bg-muted px-2 py-0.5 text-xs font-normal">
            {a.isDefault}
          </span>
        )}
      </p>
      <p className="text-sm">{address.phone}</p>
      <p className="text-sm text-muted-foreground">{addressLine(address)}</p>
    </div>
  );
}

function RemoveAddress({
  address,
  disabled,
  onConfirm,
}: {
  address: SavedAddress;
  disabled: boolean;
  onConfirm: () => void;
}) {
  return (
    <AlertDialog>
      <AlertDialogTrigger asChild>
        <Button
          size="sm"
          variant="ghost"
          disabled={disabled}
          aria-label={a.removeLabel(address.fullName)}
        >
          {a.remove}
        </Button>
      </AlertDialogTrigger>
      <AlertDialogContent>
        <AlertDialogTitle>{a.removeTitle}</AlertDialogTitle>
        <AlertDialogDescription>
          {a.removeDescription(address.fullName)}
          {address.isDefault && ` ${a.removeDefaultNote}`}
        </AlertDialogDescription>
        <AlertDialogFooter>
          <AlertDialogCancel>{a.keep}</AlertDialogCancel>
          <AlertDialogAction onClick={onConfirm}>{a.confirmRemove}</AlertDialogAction>
        </AlertDialogFooter>
      </AlertDialogContent>
    </AlertDialog>
  );
}
